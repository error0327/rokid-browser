package de.baumann.browser.unit;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.preference.PreferenceManager;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import de.baumann.browser.R;
import de.baumann.browser.database.FaviconHelper;

public class FaviconLoader {
    private static final int[] CAT_ICONS = {
            R.drawable.icon_cat_happy,
            R.drawable.icon_cat_grumpy,
            R.drawable.icon_cat_surprised
    };

    private final FaviconHelper faviconHelper;
    private final boolean catMode;
    private final LruCache<String, Bitmap> bitmapCache = new LruCache<>(40);
    private final Set<String> missingFavicons = new HashSet<>();

    public FaviconLoader(Context context) {
        Context appContext = context.getApplicationContext();
        this.faviconHelper = new FaviconHelper(appContext);
        this.catMode = PreferenceManager.getDefaultSharedPreferences(appContext)
                .getBoolean("cat_mode_enabled", false);
    }

    public void load(String url, ImageView target) {
        if (url != null && !url.trim().isEmpty()) {
            Bitmap cached = bitmapCache.get(url);
            if (cached != null && !cached.isRecycled()) {
                target.setImageBitmap(cached);
                return;
            }
            if (!missingFavicons.contains(url)) {
                try {
                    Bitmap bitmap = faviconHelper.getFavicon(url);
                    if (bitmap != null && !bitmap.isRecycled()) {
                        bitmapCache.put(url, bitmap);
                        target.setImageBitmap(bitmap);
                        return;
                    }
                } catch (Exception ignored) { }
                missingFavicons.add(url);
            }
        }
        int fallback = catMode
                ? CAT_ICONS[ThreadLocalRandom.current().nextInt(CAT_ICONS.length)]
                : R.drawable.icon_image_broken;
        target.setImageResource(fallback);
    }
}