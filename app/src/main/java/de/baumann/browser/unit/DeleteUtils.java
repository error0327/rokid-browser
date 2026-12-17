package de.baumann.browser.unit;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewDatabase;

import androidx.preference.PreferenceManager;

import de.baumann.browser.activity.Settings_Menu;
import de.baumann.browser.browser.ProfileList;

public class DeleteUtils {

    public static void executeDeletion(Context context, boolean cache, boolean cookies,
                                       boolean database, boolean settings, boolean otherWebview, boolean history) {

        if (cache) {
            WebView view = new WebView(context);
            view.clearCache(true);
            view.destroy();
        }
        if (cookies) {
            CookieManager manager = CookieManager.getInstance();
            manager.removeAllCookies(removed -> manager.flush());
        }
        if (database) {
            BrowserUnit.clearBookmark(context);
            new ProfileList(context).clearDomains();
        }
        if (database || history) BrowserUnit.clearHistory(context);
        if (otherWebview) {
            WebStorage.getInstance().deleteAllData();
            WebViewDatabase.getInstance(context).clearHttpAuthUsernamePassword();
            android.webkit.GeolocationPermissions.getInstance().clearAll();
        }
        if (settings) {
            ProfileList sites = new ProfileList(context);
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
            SharedPreferences.Editor editor = prefs.edit();
            for (String key : prefs.getAll().keySet()) {
                // A favorite is saved browsing data, independent of browser preferences.
                if (!sites.isSitePreference(key) && !key.equals("saved_key_ok") && !key.equals("favoriteURL")) {
                    editor.remove(key);
                }
            }
            editor.apply();
            context.getSharedPreferences(Settings_Menu.PREF_NAME, Context.MODE_PRIVATE).edit().clear().apply();
            MenuHelper.loadMenuList(context);
            PreferenceManager.setDefaultValues(context, de.baumann.browser.R.xml.preference_profile_standard, true);
        }
    }

    public static void checkAndExecuteAutoDelete(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        if (prefs.getBoolean("auto_delete_exit", false)) {
            executeDeletion(
                    context,
                    prefs.getBoolean("delete_cache", false),
                    prefs.getBoolean("delete_cookies", false),
                    prefs.getBoolean("delete_database", false),
                    prefs.getBoolean("delete_settings", false),
                    prefs.getBoolean("delete_other", false),
                    prefs.getBoolean("delete_history", false)
            );
            Log.d("Autodelete", "Data cleared on exit");
        }
    }
}