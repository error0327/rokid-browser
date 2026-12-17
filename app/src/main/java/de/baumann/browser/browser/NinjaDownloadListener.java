package de.baumann.browser.browser;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.MimeTypeMap;
import android.webkit.URLUtil;
import android.webkit.WebView;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONObject;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

import de.baumann.browser.R;
import de.baumann.browser.activity.BrowserActivity;
import de.baumann.browser.unit.BrowserUnit;
import de.baumann.browser.unit.HelperUtils;
import de.baumann.browser.view.CatToast;
import de.baumann.browser.view.NinjaWebView;

public class NinjaDownloadListener implements DownloadListener {

    private static final String TAG = "FOSS Browser";
    private final WebView webView;

    public NinjaDownloadListener(WebView webView) {
        this.webView = webView;
    }

    @Override
    public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimeType, long contentLength) {
        Context context = webView.getContext();
        if (context instanceof Activity) {
            saveAs((Activity) context, webView, url, null, mimeType);
        } else {
            Log.e(TAG, "Context is not an Activity; cannot show saveAs dialog.");
        }
    }

    private static String prepareInitialFilename(WebView webView, String url, String customName, String mimeType) {
        if (customName != null && !customName.isEmpty()) {
            return customName;
        }

        // Dateiname mit Zeitstempel für Blobs und Data-URIs generieren
        if (url != null && (url.startsWith("blob:") || url.startsWith("data:"))) {
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String domain = (webView != null) ? HelperUtils.domain(webView.getUrl()) : "download";
            String ext = "bin";

            if (mimeType != null) {
                if (mimeType.contains("pdf")) ext = "pdf";
                else if (mimeType.contains("image/png")) ext = "png";
                else if (mimeType.contains("image/jpeg")) ext = "jpg";
            }
            return domain + "_" + timestamp + "." + ext;
        }

        // Standard-Erkennung für reguläre HTTP/HTTPS-Links
        String guessed = URLUtil.guessFileName(url, null, mimeType);
        int queryIndex = guessed.indexOf("?");
        if (queryIndex != -1) guessed = guessed.substring(0, queryIndex);

        int hashIndex = guessed.indexOf("#");
        if (hashIndex != -1) guessed = guessed.substring(0, hashIndex);

        return guessed;
    }

    @SuppressLint("SetTextI18n")
    public static void saveAs(final Activity activity, final WebView webView, final String url, final String name, final String mimeType) {
        if (url == null) return;

        try {
            BrowserController browserController = NinjaWebView.getBrowserController();
            if (browserController == null) return;

            String filename = prepareInitialFilename(webView, url, name, mimeType);
            String prefix = filename;
            String extension = ".bin";

            int dotIndex = filename.lastIndexOf(".");
            if (dotIndex > 0 && dotIndex < filename.length() - 1) {
                prefix = filename.substring(0, dotIndex);
                extension = filename.substring(dotIndex);
            }

            View dialogView = View.inflate(activity, R.layout.dialog_edit, null);
            EditText editTop = dialogView.findViewById(R.id.editTop);
            EditText editBottom = dialogView.findViewById(R.id.editBottom);

            ((TextInputLayout) dialogView.findViewById(R.id.editTopLayout)).setHint(activity.getString(R.string.dialog_title_hint));
            ((TextInputLayout) dialogView.findViewById(R.id.editBottomLayout)).setHint(activity.getString(R.string.dialog_extension_hint));

            editTop.setText(prefix);
            editBottom.setText(extension.length() <= 8 ? extension : ".bin");

            MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(activity)
                    .setView(dialogView)
                    .setNegativeButton(activity.getString(R.string.app_cancel), (dialog, which) -> dialog.cancel())
                    .setPositiveButton(activity.getString(R.string.app_ok), (dialog, which) -> {
                        String title = editTop.getText().toString().trim();
                        String extInput = editBottom.getText().toString().trim();
                        if (!extInput.isEmpty() && !extInput.startsWith(".")) {
                            extInput = "." + extInput;
                        }

                        if (title.isEmpty() || extInput.isEmpty() || extInput.equals(".")) {
                            CatToast.show(activity, activity.getString(R.string.toast_input_empty), 3);
                            return;
                        }

                        String finalFileName = title + extInput;

                        if (url.startsWith("blob:")) {
                            handleBlobDownload(activity, webView, url, mimeType, finalFileName);
                        } else if (url.startsWith("data:")) {
                            saveBytesToMediaStore(activity, url, finalFileName, mimeType);
                        } else {
                            enqueueSystemDownload(activity, url, finalFileName, extInput);
                        }
                    });

            AlertDialog dialog = builder.create();
            HelperUtils.setupCardView(activity, dialogView, filename, url, webView, activity.getString(R.string.menu_save_as), dialog, true);
            Objects.requireNonNull(dialog.getWindow()).setGravity(Gravity.BOTTOM);
            dialog.show();
            if (activity instanceof BrowserActivity browser) browser.useGlassesDialogKeyboard(dialog, editTop, editBottom);

        } catch (Exception e) {
            Log.e(TAG, "SaveAs error: ", e);
        }
    }
    private static void handleBlobDownload(Activity activity, WebView webView, String url, String mimeType, String finalFileName) {
        if (webView == null) return;

        String safeUrl = JSONObject.quote(url);
        String safeMime = JSONObject.quote(mimeType != null ? mimeType : "");
        String safeName = JSONObject.quote(finalFileName);

        String jsCode = "(function() {" +
                "  try {" +
                "    if (!window.AndroidInterface) return 'NO_INTERFACE';" +
                "    fetch(" + safeUrl + ")" +
                "      .then(response => response.blob())" +
                "      .then(blob => {" +
                "        const reader = new FileReader();" +
                "        reader.onloadend = () => {" +
                "          window.AndroidInterface.processBlobSaveAs(reader.result, " + safeMime + ", " + safeName + ");" +
                "        };" +
                "        reader.readAsDataURL(blob);" +
                "      })" +
                "      .catch(err => console.error('Blob fetch error:', err));" +
                "    return 'OK';" +
                "  } catch (err) {" +
                "    console.error('Blob script error:', err);" +
                "    return 'ERROR';" +
                "  }" +
                "})();";

        activity.runOnUiThread(() -> webView.evaluateJavascript(jsCode, result -> {
            // Zeigt die Snackbar nur, wenn JS blockiert ist (null) oder das Skript nicht starten konnte
            if (!"\"OK\"".equals(result)) {
                Snackbar snackbar = Snackbar.make(webView, R.string.hint_blob, Snackbar.LENGTH_SHORT);
                HelperUtils.makeSnackbarRound(snackbar);
                snackbar.setAction(activity.getString(R.string.app_ok), v -> {
                    if (webView.getUrl() != null) {
                        BrowserUnit.intentURL(activity, Uri.parse(webView.getUrl()));
                    }
                });
                snackbar.show();
            }
        }));
    }

    private static void enqueueSystemDownload(Activity activity, String url, String finalFileName, String extension) {
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url));
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setTitle(finalFileName);

            String cleanExt = extension.length() > 1 ? extension.substring(1).toLowerCase() : "";
            String resolvedMime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(cleanExt);
            if (resolvedMime != null) {
                request.setMimeType(resolvedMime);
            }

            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, finalFileName);

            DownloadManager manager = (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
            if (manager != null) {
                manager.enqueue(request);
            }
        } catch (Exception e) {
            Log.e(TAG, "DownloadManager error: ", e);
        }
    }

    public static void saveBytesToMediaStore(Context context, String dataUrl, String savedFileName, String mimeType) {
        new Thread(() -> {
            try {
                byte[] decodedBytes = new DataURIParser(dataUrl).getImageData();
                if (decodedBytes == null || decodedBytes.length == 0) return;

                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, savedFileName);
                values.put(MediaStore.MediaColumns.MIME_TYPE, mimeType != null ? mimeType : "application/octet-stream");
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);

                ContentResolver resolver = context.getContentResolver();
                Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);

                if (uri != null) {
                    try (OutputStream os = resolver.openOutputStream(uri)) {
                        if (os != null) {
                            os.write(decodedBytes);
                            os.flush();
                        }
                    }

                    // Garantiert die Ausführung auf dem UI-Thread
                    new Handler(Looper.getMainLooper()).post(() -> {
                        String text = context.getString(R.string.app_done) + ". " + context.getString(R.string.menu_download) + "?";
                        CatToast.show(context, text, 1);
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "MediaStore write error: ", e);
                new Handler(Looper.getMainLooper()).post(() ->
                        CatToast.show(context, context.getString(R.string.app_error) + ": " + e.getLocalizedMessage(), 2)
                );
            }
        }).start();
    }

    public static class DataURIParser {
        private final byte[] imageData;

        public DataURIParser(String url) {
            if (url == null || !url.startsWith("data:")) {
                this.imageData = new byte[0];
                return;
            }

            int commaIndex = url.indexOf(",");
            String data = (commaIndex != -1) ? url.substring(commaIndex + 1) : "";

            byte[] decoded;
            try {
                if (url.contains(";base64")) {
                    decoded = Base64.decode(data, Base64.DEFAULT);
                } else {
                    decoded = Uri.decode(data).getBytes(StandardCharsets.UTF_8);
                }
            } catch (Exception e) {
                decoded = new byte[0];
            }
            this.imageData = decoded;
        }

        public byte[] getImageData() {
            return imageData;
        }
    }
}
