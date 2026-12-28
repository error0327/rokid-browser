package de.baumann.browser.browser;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Message;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.HttpAuthHandler;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.ByteArrayInputStream;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import de.baumann.browser.R;
import de.baumann.browser.database.Record;
import de.baumann.browser.database.RecordAction;
import de.baumann.browser.database.RecordUnit;
import de.baumann.browser.unit.HelperUtils;
import de.baumann.browser.unit.TrackingUtils;
import de.baumann.browser.view.CatToast;
import de.baumann.browser.view.NinjaWebView;

public class NinjaWebViewClient extends WebViewClient {

    private final NinjaWebView ninjaWebView;
    private final Context context;
    private final SharedPreferences sp;
    private final AdBlock adBlock;

    private View errorLayout;
    private ImageView errorIcon;
    private TextView errorTitle;
    private TextView errorMessage;
    private TextView errorCode;
    private boolean hasError;

    public boolean hasError() {
        return hasError;
    }

    public View getErrorLayout() {
        return errorLayout;
    }

    public NinjaWebViewClient(@NonNull NinjaWebView ninjaWebView) {
        this.ninjaWebView = ninjaWebView;
        this.context = ninjaWebView.getContext();
        this.sp = PreferenceManager.getDefaultSharedPreferences(context);
        this.adBlock = new AdBlock(context);
    }

    @Override
    public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
        // Never reload a WebView whose renderer has exited.
        if (HelperUtils.getActivity(context) instanceof de.baumann.browser.activity.BrowserActivity activity) {
            activity.replaceLostTab(ninjaWebView);
        }
        return true;
    }

    @Override
    public void onPageStarted(WebView view, String url, Bitmap favicon) {
        if (view instanceof NinjaWebView web && web.isForeground()
                && HelperUtils.getActivity(view.getContext()) instanceof de.baumann.browser.activity.BrowserActivity activity) {
            activity.pageStarted();
        }

        ninjaWebView.resetPageFit();
        hideNativeErrorOverlay(view);
        // Fallback für ältere Android-Geräte (prüft den Boolean direkt mit)
        TrackingUtils.FingerprintProtector.injectFallback(view, ninjaWebView.isFingerPrintProtection());
        TrackingUtils.DrmWorkaround.injectFallback(view, url);

        super.onPageStarted(view, url, favicon);

        ninjaWebView.resetFavicon();
        String profile = ninjaWebView.siteProfile();
        if (sp.getBoolean(profile + "_deny_cookie_banners", true)) {
            String script = BannerBlock.getBannerBlockScriptPageStarted();
            view.evaluateJavascript(script, null);
        }
    }

    @Override
    public void onPageFinished(WebView view, String url) {
        super.onPageFinished(view, url);
        ninjaWebView.installLegacyPlaybackEvents();
        WebLayoutCompat.apply(view, url);
        // Restored background tabs may finish without becoming visible.
        if (!ninjaWebView.isForeground()) TrackingUtils.DrmWorkaround.injectFallback(view, url);
        if (sp.getBoolean(NinjaWebView.TRANSPARENT, false)) ninjaWebView.applyTransparency();
        ninjaWebView.fitWideDocument();

        if (ninjaWebView.isForeground()) ninjaWebView.invalidate();
        else ninjaWebView.postInvalidate();

        CookieManager.getInstance().flush();
        sp.edit().putString("mCurrentUrl", url).apply();

        if (ninjaWebView.isSaveData()) {
            view.evaluateJavascript("document.querySelectorAll('video').forEach(v => v.pause());", null);
        }

        if (ninjaWebView.isHistory() && !hasError && url.equals(ninjaWebView.getUrl())) {
            RecordAction action = new RecordAction(context);
            action.open(true);
            try {
                if (action.checkUrl(url, RecordUnit.TABLE_HISTORY)) {
                    action.deleteURL(url, RecordUnit.TABLE_HISTORY);
                }
                action.addHistory(new Record(ninjaWebView.getTitle(), url, System.currentTimeMillis(), 0));
            } finally {
                action.close();
            }
        }

        String profile = ninjaWebView.siteProfile();
        if (sp.getBoolean(profile + "_deny_cookie_banners", true)) {
            String script = BannerBlock.getBannerBlockScriptPageFinished();
            view.evaluateJavascript(script, null);
        }

        BrowserController controller = NinjaWebView.getBrowserController();
        controller.saveOpenedTabs();
    }

    @Override
    public void onPageCommitVisible(WebView view, String url) {
        super.onPageCommitVisible(view, url);
        ninjaWebView.installLegacyPlaybackEvents();
        WebLayoutCompat.apply(view, url);
        ninjaWebView.schedulePageFit();
        if (!hasError && !"about:blank".equals(url) && ninjaWebView.isForeground()
                && HelperUtils.getActivity(context) instanceof de.baumann.browser.activity.BrowserActivity activity) {
            activity.pageVisible(ninjaWebView);
        }
        // Older WebViews can still be running the previous document at onPageStarted.
        TrackingUtils.DrmWorkaround.injectFallback(view, url);
        if (view instanceof NinjaWebView) {
            if (sp.getBoolean(NinjaWebView.TRANSPARENT, false)) ninjaWebView.applyTransparency();
            ((NinjaWebView) view).applyCustomSelectionStyle();
        }
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        final Uri uri = request.getUrl();
        final String url = uri.toString();

        if (url.startsWith("http:") || url.startsWith("https:")) {
            // Nur für Hauptseiten-Navigation (keine unsichtbaren Werbe-Iframes abfangen)
            if (request.isForMainFrame() && ninjaWebView != null) {
                // 1. Profil bei Domainwechsel zurücksetzen
                if (!Objects.equals(HelperUtils.domain(view.getUrl()), HelperUtils.domain(url))
                        && sp.getBoolean("sp_standard_always", true)) {
                    sp.edit().putString("profile", "profileStandard").apply();
                }
                // 2. Tracking-Parameter & Redirects beim Link-Klick bereinigen
                String cleanUrl = TrackingUtils.cleanIfEnabled(ninjaWebView, url);
                // Nur eingreifen, wenn die URL wirklich bereinigt wurde
                if (!cleanUrl.equals(url)) {
                    ninjaWebView.loadUrl(cleanUrl);
                    return true;
                }
                ninjaWebView.initPreferences(url);
            }
            // Unveränderte Links lädt die WebView direkt selbst
            return false;
        }

        // Lokale file:// Navigation nur erlauben, wenn man sich bereits in einer lokalen Datei befindet
        if (url.startsWith("file://")) {
            String current = view.getUrl();
            return current == null || !current.startsWith("file://");
        }

        // Externe App-Links (mailto:, tel:, intent://) sicher an Android übergeben
        try {
            Intent intent;
            if (url.startsWith("intent://")) {
                intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                intent.addCategory(Intent.CATEGORY_BROWSABLE);
                intent.setComponent(null);
                intent.setSelector(null);
            } else {
                intent = new Intent(Intent.ACTION_VIEW, uri);
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(Intent.createChooser(intent, url));
        } catch (Exception ignored) {
        }
        return true;
    }

    @Override
    public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
        if (ninjaWebView.isAdBlock() && adBlock.isAd(request.getUrl().toString())) {
            return new WebResourceResponse(
                    "text/plain",
                    "UTF-8",
                    new ByteArrayInputStream(new byte[0])
            );
        }
        return super.shouldInterceptRequest(view, request);
    }

    @Override
    public void onFormResubmission(WebView view, @NonNull final Message doNotResend, @NonNull final Message resend) {
        Activity activity = HelperUtils.getActivity(context);
        // 1. Schutz vor BadTokenException, falls die Activity bereits beendet wird
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            doNotResend.sendToTarget();
            return;
        }

        // 2. LayoutInflater der Activity nutzen (saubereres Theming als View.inflate)
        View dialogView = LayoutInflater.from(activity).inflate(R.layout.dialog_menu, null);
        AtomicBoolean isHandled = new AtomicBoolean(false);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(dialogView)
                .setPositiveButton(R.string.app_ok, (d, which) -> {
                    if (isHandled.compareAndSet(false, true)) {
                        resend.sendToTarget();
                    }
                })
                .setNegativeButton(R.string.app_cancel, (d, which) -> d.cancel())
                // 3. OnDismissListener fängt ALLE Schließ-Szenarien ab (auch programmatisches dismiss())
                .setOnDismissListener(d -> {
                    if (isHandled.compareAndSet(false, true)) {
                        doNotResend.sendToTarget();
                    }
                })
                .create();

        String message = activity.getString(R.string.dialog_content_resubmission);
        HelperUtils.setupCardView(activity, dialogView, view.getTitle(), view.getUrl(), view, message, dialog, true);
        dialog.show();
        Objects.requireNonNull(dialog.getWindow()).setGravity(Gravity.BOTTOM);
    }

    @SuppressLint("WebViewClientOnReceivedSslError")
    @Override
    public void onReceivedSslError(WebView view, final SslErrorHandler handler, SslError error) {
        // 1. Nur bei der Haupt-URL nachfragen, Sub-Ressourcen (Bilder/Tracker) still blockieren
        String failingUrl = error.getUrl();
        String mainUrl = view.getUrl();
        if (failingUrl != null && mainUrl != null && !failingUrl.equals(mainUrl)) {
            handler.cancel();
            return;
        }

        // 2. Activity sicher ermitteln & Lifecycle prüfen (wie bei onFormResubmission)
        Activity activity = HelperUtils.getActivity(context);
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            handler.cancel();
            return;
        }

        // Kein view.stopLoading() hier! Sonst greift handler.proceed() bei Klick auf OK nicht mehr.

        String reason = switch (error.getPrimaryError()) {
            case SslError.SSL_UNTRUSTED -> "Certificate authority is not trusted.";
            case SslError.SSL_EXPIRED -> "Certificate has expired.";
            case SslError.SSL_IDMISMATCH -> "Certificate hostname mismatch.";
            case SslError.SSL_NOTYETVALID -> "Certificate is not yet valid.";
            case SslError.SSL_DATE_INVALID -> "Certificate date is invalid.";
            default -> "Certificate is invalid.";
        };

        View dialogView = LayoutInflater.from(activity).inflate(R.layout.dialog_menu, null);
        AtomicBoolean isHandled = new AtomicBoolean(false);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(dialogView)
                .setCancelable(false) // Verhindert versehentliches Wegklicken bei Sicherheitswarnung
                .setPositiveButton(R.string.app_ok, (d, which) -> {
                    if (isHandled.compareAndSet(false, true)) {
                        handler.proceed();
                    }
                })
                .setNegativeButton(R.string.app_cancel, (d, which) -> d.cancel())
                .setOnDismissListener(d -> {
                    if (isHandled.compareAndSet(false, true)) {
                        handler.cancel();
                    }
                })
                .create();

        String displayUrl = failingUrl != null ? failingUrl : mainUrl;
        String message = reason + "\n\n" + activity.getString(R.string.dialog_content_ssl_error);

        HelperUtils.setupCardView(activity, dialogView, HelperUtils.domain(displayUrl), displayUrl, view, message, dialog, true);
        dialog.show();
        Objects.requireNonNull(dialog.getWindow()).setGravity(Gravity.BOTTOM);
    }

    @Override
    public void onReceivedHttpAuthRequest(WebView view, @NonNull final HttpAuthHandler handler, String host, String realm) {
        // 1. Activity sicher ermitteln & Lifecycle prüfen
        Activity activity = HelperUtils.getActivity(context);
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            handler.cancel();
            return;
        }

        // Kein view.stopLoading()! WebView pausiert die Anfrage automatisch bis handler.proceed()

        View dialogView = LayoutInflater.from(activity).inflate(R.layout.dialog_edit, null);
        AtomicBoolean isHandled = new AtomicBoolean(false);

        // 2. TextInputLayouts & EditTexts aus deinem XML holen und für Login konfigurieren
        TextInputLayout userLayout = dialogView.findViewById(R.id.editTopLayout);
        TextInputEditText userInput = dialogView.findViewById(R.id.editTop);
        userLayout.setHint(activity.getString(R.string.dialog_sign_in_username));
        userInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        userInput.setAutofillHints(View.AUTOFILL_HINT_USERNAME);

        TextInputLayout passLayout = dialogView.findViewById(R.id.editBottomLayout);
        TextInputEditText passInput = dialogView.findViewById(R.id.editBottom);
        passLayout.setHint(activity.getString(R.string.dialog_sign_in_password));
        passLayout.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        passInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passInput.setAutofillHints(View.AUTOFILL_HINT_PASSWORD);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(dialogView)
                .setCancelable(false)
                .setPositiveButton(R.string.app_ok, (d, which) -> {
                    if (isHandled.compareAndSet(false, true)) {
                        String user = userInput.getText() != null ? userInput.getText().toString() : "";
                        String pass = passInput.getText() != null ? passInput.getText().toString() : "";
                        handler.proceed(user, pass);
                    }
                })
                .setNegativeButton(R.string.app_cancel, (d, which) -> d.cancel())
                .setOnDismissListener(d -> {
                    if (isHandled.compareAndSet(false, true)) {
                        handler.cancel();
                    }
                })
                .create();

        // 3. Message & CardView konfigurieren
        String message = (realm != null && !realm.trim().isEmpty()) ? realm : "";
        String displayUrl = view.getUrl() != null ? view.getUrl() : host;

        HelperUtils.setupCardView(activity, dialogView, host, displayUrl, view, message, dialog, true);
        dialog.show();
        Objects.requireNonNull(dialog.getWindow()).setGravity(Gravity.BOTTOM);
    }


    // =========================================================================
    // Natives XML-Fehler-Overlay
    // =========================================================================

    @Override
    public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
        if (request == null || !request.isForMainFrame()) {
            super.onReceivedError(view, request, error);
            return;
        }

        String url = request.getUrl().toString();
        String desc = (error != null && error.getDescription() != null)
                ? error.getDescription().toString()
                : "ERR_UNKNOWN";

        showNativeErrorOverlay(view, url, desc);
    }

    private void showNativeErrorOverlay(WebView view, String url, String rawDescription) {
        hasError = true;

        if (!(view.getParent() instanceof ViewGroup parent)) return;

        if (errorLayout == null) {
            errorLayout = LayoutInflater.from(context).inflate(R.layout.layout_error, parent, false);
            errorIcon = errorLayout.findViewById(R.id.error_icon);
            errorMessage = errorLayout.findViewById(R.id.error_message);
            errorTitle = errorLayout.findViewById(R.id.error_title);
            errorCode = errorLayout.findViewById(R.id.error_code);
        }

        // Sicherstellen, dass errorLayout sauber im aktuellen Parent hängt (wichtig nach Tab-Wechseln)
        if (errorLayout.getParent() != parent) {
            if (errorLayout.getParent() instanceof ViewGroup oldParent) {
                oldParent.removeView(errorLayout);
            }
            parent.addView(errorLayout);
        }

        int[] catIcons = {
                R.drawable.icon_cat_happy,
                R.drawable.icon_cat_grumpy,
                R.drawable.icon_cat_surprised
        };

        boolean catMode = sp.getBoolean("cat_mode_enabled", false);
        int iconRes = catMode
                ? catIcons[java.util.concurrent.ThreadLocalRandom.current().nextInt(catIcons.length)]
                : R.drawable.icon_alert;

        errorIcon.setImageResource(iconRes);

        errorMessage.setText(url);

        String title = view.getTitle();
        String m = context.getString(R.string.app_error) + ": " + rawDescription;
        errorTitle.setText((title != null && !title.isEmpty()) ? title : context.getString(R.string.app_error));
        errorCode.setText(m);

        errorLayout.findViewById(R.id.error_retry_button).setOnClickListener(v -> {
            hideNativeErrorOverlay(view);
            view.loadUrl(url);
        });

        view.setVisibility(View.INVISIBLE);
        errorLayout.setVisibility(View.VISIBLE);
        errorLayout.bringToFront();
    }

    private void hideNativeErrorOverlay(WebView view) {
        hasError = false;

        if (errorLayout != null) {
            errorLayout.setVisibility(View.GONE);
            if (errorLayout.getParent() instanceof ViewGroup parent) {
                parent.removeView(errorLayout);
            }
        }
        // WebView IMMER wieder sichtbar schalten, damit sie nie unsichtbar hängen bleibt
        if (view.getVisibility() != View.VISIBLE) {
            view.setVisibility(View.VISIBLE);
        }
    }
}
