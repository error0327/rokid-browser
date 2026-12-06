package de.baumann.browser.browser;

import android.app.Dialog;
import android.net.Uri;
import android.view.View;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.List;

import de.baumann.browser.database.Record;
import de.baumann.browser.view.AdapterRecord;

public interface BrowserController {
    void updateProgress(int progress);
    void showAlbum(AlbumController albumController);
    void removeAlbum(AlbumController albumController);
    void showFileChooser(ValueCallback<Uri[]> filePathCallback);
    void onShowCustomView(View view, WebChromeClient.CustomViewCallback callback);
    void hideOverview();
    void shareLink(String title, String url);
    void hideSearch();
    void reloadWebview();
    void onHideCustomView();
    void showDialogFastToggle(String title, String url, FloatingActionButton floatingActionButton);
    void setProfileIcon (FloatingActionButton floatingActionButton, String url);
    void showOverflow(Dialog dialog, int hideMenu, String title, String url, final AdapterRecord adapterRecord, List<Record> recordList, int location);
    void updateOmniBox();
    void saveOpenedTabs();
}