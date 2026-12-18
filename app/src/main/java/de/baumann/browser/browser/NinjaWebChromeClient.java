package de.baumann.browser.browser;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.net.Uri;
import android.os.Message;
import android.util.Log;
import android.view.View;
import android.webkit.ConsoleMessage;
import android.webkit.GeolocationPermissions;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import de.baumann.browser.R;
import de.baumann.browser.activity.BrowserActivity;
import de.baumann.browser.unit.BrowserUnit;
import de.baumann.browser.unit.HelperUtils;
import de.baumann.browser.view.CatToast;
import de.baumann.browser.view.NinjaWebView;

public class NinjaWebChromeClient extends WebChromeClient {

    private static final String TAG = "NinjaWebChromeClient";
    private final NinjaWebView ninjaWebView;
    private final BrowserActivity activity;

    public NinjaWebChromeClient(@NonNull NinjaWebView ninjaWebView) {
        this.ninjaWebView = ninjaWebView;
        this.activity = (ninjaWebView.getContext() instanceof BrowserActivity act) ? act : null;
    }

    // WebView stretches its tiny default play icon over the entire video,
    // including full-width background videos. Leave room around it on the HUD.
    @Override
    public Bitmap getDefaultVideoPoster() {
        Bitmap poster = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(poster);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.BLACK);
        canvas.drawCircle(160, 90, 16, paint);
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        canvas.drawCircle(160, 90, 15, paint);
        paint.setStyle(Paint.Style.FILL);
        Path triangle = new Path();
        triangle.moveTo(156, 82);
        triangle.lineTo(168, 90);
        triangle.lineTo(156, 98);
        triangle.close();
        canvas.drawPath(triangle, paint);
        return poster;
    }

    // =========================================================================
    // 1. JAVASCRIPT DIALOGE & KONSOLE
    // =========================================================================

    @Override
    public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
        showJsDialog(message, result, false);
        return true;
    }

    @Override
    public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
        showJsDialog(message, result, true);
        return true;
    }

    @Override
    public boolean onJsBeforeUnload(WebView view, String url, String message, JsResult result) {
        showJsDialog(message, result, true);
        return true;
    }

    @Override
    public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, JsPromptResult result) {
        Context context = ninjaWebView.getContext();

        com.google.android.material.textfield.TextInputLayout textInputLayout =
                new com.google.android.material.textfield.TextInputLayout(context, null,
                        com.google.android.material.R.attr.textInputOutlinedStyle);
        com.google.android.material.textfield.TextInputEditText input =
                new com.google.android.material.textfield.TextInputEditText(textInputLayout.getContext());
        input.setText(defaultValue);
        input.setSingleLine(true);
        textInputLayout.addView(input);

        FrameLayout container = new FrameLayout(context);
        int margin = (int) (24 * context.getResources().getDisplayMetrics().density);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(margin, margin / 2, margin, 0);
        textInputLayout.setLayoutParams(params);
        container.addView(textInputLayout);

        new MaterialAlertDialogBuilder(context)
                .setTitle(message)
                .setView(container)
                .setCancelable(false)
                .setOnCancelListener(d -> result.cancel())
                .setPositiveButton(android.R.string.ok, (d, w) ->
                        result.confirm(input.getText() != null ? input.getText().toString() : ""))
                .setNegativeButton(android.R.string.cancel, (d, w) -> result.cancel())
                .show();
        return true;
    }

    private void showJsDialog(String message, JsResult result, boolean hasCancel) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(ninjaWebView.getContext())
                .setMessage(message)
                .setCancelable(false)
                .setOnCancelListener(d -> result.cancel())
                .setPositiveButton(android.R.string.ok, (d, w) -> result.confirm());

        if (hasCancel) {
            builder.setNegativeButton(android.R.string.cancel, (d, w) -> result.cancel());
        }
        builder.show();
    }

    @Override
    public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
        if (consoleMessage != null && consoleMessage.message() != null
                && consoleMessage.message().contains("NotAllowedError: Write permission denied.")) {
            CatToast.show(ninjaWebView.getContext(), R.string.app_error_copy, 2);
            return true;
        }
        return false;
    }

    // =========================================================================
    // 2. FORTSCHRITT, TITEL, FAVICON & POPUPS
    // =========================================================================

    @Override
    public void onProgressChanged(WebView view, int progress) {
        super.onProgressChanged(view, progress);
        ninjaWebView.updateTitle(progress);

        String url = ninjaWebView.getUrl();
        if (url == null || url.isEmpty()) return;

        String rawTitle = ninjaWebView.getTitle();
        String newTitle = (rawTitle == null || rawTitle.isEmpty()) ? HelperUtils.domain(url) : rawTitle;

        if (!newTitle.equals(ninjaWebView.getAlbumTitle()) || !url.equals(ninjaWebView.getAlbumUrl())) {
            ninjaWebView.updateTitle(newTitle, url);
        }
    }

    @Override
    public void onReceivedIcon(WebView view, Bitmap icon) {
        ninjaWebView.setFavicon(icon);
        super.onReceivedIcon(view, icon);
    }

    @Override
    public boolean onCreateWindow(WebView view, boolean dialog, boolean userGesture, Message resultMsg) {
        Context context = view.getContext();
        NinjaWebView popupView = new NinjaWebView(context);
        view.addView(popupView);

        Runnable cleanup = () -> {
            if (popupView.getParent() != null) {
                view.removeView(popupView);
                popupView.destroy();
            }
        };
        popupView.postDelayed(cleanup, 3000);

        WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
        transport.setWebView(popupView);
        resultMsg.sendToTarget();

        popupView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView pv, WebResourceRequest request) {
                popupView.removeCallbacks(cleanup);
                try {
                    String scheme = request.getUrl().getScheme();
                    if ("https".equals(scheme) || "http".equals(scheme)) {
                        view.loadUrl(request.getUrl().toString());
                    } else {
                        BrowserUnit.intentURL(context, request.getUrl());
                    }
                } catch (Exception e) {
                    Log.i(TAG, "shouldOverrideUrlLoading Exception: " + e);
                    Intent intent = new Intent(Intent.ACTION_VIEW, request.getUrl());
                    context.startActivity(Intent.createChooser(intent, request.getUrl().toString()));
                } finally {
                    cleanup.run();
                }
                return true;
            }

            @Override
            public boolean onRenderProcessGone(WebView pv, RenderProcessGoneDetail detail) {
                popupView.removeCallbacks(cleanup);
                cleanup.run();
                return true;
            }
        });
        return true;
    }

    // =========================================================================
    // 3. VOLLBILD (CUSTOM VIEW) & DATEI-AUSWAHL
    // =========================================================================

    @Override
    public void onShowCustomView(View view, CustomViewCallback callback) {
        BrowserController controller = NinjaWebView.getBrowserController();
        if (controller != null) controller.onShowCustomView(view, callback);
        super.onShowCustomView(view, callback);
    }

    @Override
    public void onHideCustomView() {
        BrowserController controller = NinjaWebView.getBrowserController();
        if (controller != null) controller.onHideCustomView();
        super.onHideCustomView();
    }

    @Override
    public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
        BrowserController controller = NinjaWebView.getBrowserController();
        if (controller != null) {
            controller.showFileChooser(filePathCallback);
            return true;
        }
        return false;
    }

    // =========================================================================
    // 4. BERECHTIGUNGEN (DRM, KAMERA, MIKROFON, STANDORT)
    // =========================================================================

    @Override
    public void onPermissionRequest(PermissionRequest request) {
        List<String> resources = Arrays.asList(request.getResources());

        // 1. DRM-Prüfung
        if (resources.contains(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID)) {
            SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(ninjaWebView.getContext());
            String profile = ninjaWebView.siteProfile();
            if (sp.getBoolean(profile + "_drm", true)) {
                request.grant(new String[]{PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID});
            } else {
                request.deny();
            }
            return;
        }

        if (activity == null) {
            request.deny();
            return;
        }

        // 2. Kamera & Mikrofon
        boolean needsCam = resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE);
        boolean needsMic = resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE);

        if (!needsCam && !needsMic) {
            request.deny();
            return;
        }

        List<String> granted = new ArrayList<>(2);
        Runnable finishRequest = () -> {
            if (!granted.isEmpty()) request.grant(granted.toArray(new String[0]));
            else request.deny();
        };

        if (needsCam && needsMic) {
            activity.requestCameraPermission(camOk -> {
                if (camOk) granted.add(PermissionRequest.RESOURCE_VIDEO_CAPTURE);
                activity.requestMicrophonePermission(micOk -> {
                    if (micOk) granted.add(PermissionRequest.RESOURCE_AUDIO_CAPTURE);
                    finishRequest.run();
                });
            });
        } else if (needsCam) {
            activity.requestCameraPermission(camOk -> {
                if (camOk) granted.add(PermissionRequest.RESOURCE_VIDEO_CAPTURE);
                finishRequest.run();
            });
        } else {
            activity.requestMicrophonePermission(micOk -> {
                if (micOk) granted.add(PermissionRequest.RESOURCE_AUDIO_CAPTURE);
                finishRequest.run();
            });
        }
    }

    @Override
    public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
        if (activity != null) {
            activity.requestLocationPermission(isGranted -> callback.invoke(origin, isGranted, false));
        } else {
            callback.invoke(origin, false, false);
        }
    }
}
