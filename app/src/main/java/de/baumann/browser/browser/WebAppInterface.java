package de.baumann.browser.browser;

import android.app.Activity;
import android.content.Context;
import android.util.Log;
import android.webkit.JavascriptInterface;

import androidx.annotation.Keep;

import de.baumann.browser.R;
import de.baumann.browser.view.CatToast;

@Keep
public class WebAppInterface {

    private static final String TAG = "FOSS Browser";

    private final Context mContext;

    public WebAppInterface(Context context) {
        this.mContext = context;
    }

    @JavascriptInterface
    public void processBlob(String base64Data, String mimeType, String fileName) {
        if (base64Data == null || base64Data.isEmpty()) return;

        try {
            // Sicherstellen, dass der String das "data:"-Präfix für den DataURIParser hat
            String dataUrl = base64Data.startsWith("data:")
                    ? base64Data
                    : "data:" + (mimeType != null ? mimeType : "application/octet-stream") + ";base64," + base64Data;

            // Nutzt die moderne MediaStore-Methode aus NinjaDownloadListener
            NinjaDownloadListener.saveBytesToMediaStore(mContext, dataUrl, fileName, mimeType);

        } catch (Exception e) {
            Log.e(TAG, "Blob save error: ", e);
            showErrorToast(e.getLocalizedMessage());
        }
    }

    // JavaScript-Schnittstelle für den "Speichern unter..."-Dialog
    @JavascriptInterface
    public void processBlobSaveAs(String base64Data, String mimeType, String finalFileName) {
        processBlob(base64Data, mimeType, finalFileName);
    }

    private void showErrorToast(String errorMessage) {
        if (mContext instanceof Activity activity) {
            activity.runOnUiThread(() ->
                    CatToast.show(mContext, mContext.getString(R.string.app_error) + ": " + errorMessage, 2)
            );
        }
    }
}
