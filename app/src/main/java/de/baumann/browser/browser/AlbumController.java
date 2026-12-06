package de.baumann.browser.browser;

import android.graphics.Bitmap;

public interface AlbumController {
    String getAlbumTitle();
    String getAlbumUrl();
    Bitmap getFavicon();
    void activate();
    void deactivate();
}
