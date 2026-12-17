package de.baumann.browser.unit;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import de.baumann.browser.R;
import de.baumann.browser.activity.Settings_Menu;
import de.baumann.browser.view.MenuItemOverflow;

public class MenuHelper {

    public static class MenuMeta {
        public final int titleResId;
        public final int iconResId;

        public MenuMeta(int titleResId, int iconResId) {
            this.titleResId = titleResId;
            this.iconResId = iconResId;
        }
    }

    // ZENTRALE ZUORDNUNG: Reihenfolge = Standard-Sortierung beim ersten Start
    private static final Map<String, MenuMeta> MENU_REGISTRY = new LinkedHashMap<>();

    static {
        MENU_REGISTRY.put("menu_openFav", new MenuMeta(R.string.menu_openFav, R.drawable.icon_fav));
        MENU_REGISTRY.put("menu_fav", new MenuMeta(R.string.menu_fav, R.drawable.icon_fav_plus));
        MENU_REGISTRY.put("main_menu_new_tabOpen", new MenuMeta(R.string.main_menu_new_tabOpen, R.drawable.icon_tab_plus));
        MENU_REGISTRY.put("main_menu_new_tab", new MenuMeta(R.string.main_menu_new_tab, R.drawable.icon_tab_background));
        MENU_REGISTRY.put("menu_closeTab", new MenuMeta(R.string.menu_closeTab, R.drawable.icon_tab_remove));
        MENU_REGISTRY.put("menu_other_searchSite", new MenuMeta(R.string.menu_other_searchSite, R.drawable.icon_search_site));
        MENU_REGISTRY.put("menu_reload", new MenuMeta(R.string.menu_reload, R.drawable.icon_refresh));
        MENU_REGISTRY.put("menu_share_link", new MenuMeta(R.string.menu_share_link, R.drawable.icon_share));
        MENU_REGISTRY.put("menu_shareClipboard", new MenuMeta(R.string.menu_shareClipboard, R.drawable.icon_clipboard));
        MENU_REGISTRY.put("dialog_postOnWebsite", new MenuMeta(R.string.dialog_postOnWebsite, R.drawable.icon_post));
        MENU_REGISTRY.put("menu_save_bookmark", new MenuMeta(R.string.menu_save_bookmark, R.drawable.icon_bookmark));
        MENU_REGISTRY.put("menu_save_pdf", new MenuMeta(R.string.menu_save_pdf, R.drawable.icon_file));
        MENU_REGISTRY.put("menu_save_as", new MenuMeta(R.string.menu_save_as, R.drawable.icon_menu_save));
        MENU_REGISTRY.put("menu_shareOpenWith", new MenuMeta(R.string.menu_shareOpenWith, R.drawable.icon_share_open_with));
        MENU_REGISTRY.put("menu_download", new MenuMeta(R.string.menu_download, R.drawable.icon_download));
        MENU_REGISTRY.put("setting_label", new MenuMeta(R.string.setting_label, R.drawable.icon_settings));
        MENU_REGISTRY.put("menu_restart", new MenuMeta(R.string.menu_restart, R.drawable.icon_restart));
        MENU_REGISTRY.put("menu_quit", new MenuMeta(R.string.menu_quit, R.drawable.icon_close));
        MENU_REGISTRY.put("menu_edit", new MenuMeta(R.string.menu_edit, R.drawable.icon_edit));
        MENU_REGISTRY.put("menu_delete", new MenuMeta(R.string.menu_delete, R.drawable.icon_delete));
        MENU_REGISTRY.put("menu_delete_entry", new MenuMeta(R.string.menu_delete_entry, R.drawable.icon_delete_alt));
        MENU_REGISTRY.put("app_help", new MenuMeta(R.string.app_help, R.drawable.icon_help));
    }

    public static int getIconResId(String key) {
        MenuMeta meta = MENU_REGISTRY.get(key);
        return meta != null ? meta.iconResId : R.drawable.icon_help;
    }

    public static String getTitle(Context context, String key) {
        MenuMeta meta = MENU_REGISTRY.get(key);
        return meta != null ? context.getString(meta.titleResId) : key;
    }

    // Lädt die Liste immer mit aktuellen Icons und ergänzt neue Menüpunkte nach App-Updates
    public static List<MenuItemOverflow> loadMenuList(Context context) {
        SharedPreferences sp = context.getSharedPreferences(Settings_Menu.PREF_NAME, Context.MODE_PRIVATE);
        String jsonString = sp.getString(Settings_Menu.KEY_LIST, null);
        List<MenuItemOverflow> list = new ArrayList<>();
        Set<String> loadedKeys = new HashSet<>();

        if (jsonString != null) {
            try {
                JSONArray jsonArray = new JSONArray(jsonString);
                for (int i = 0; i < jsonArray.length(); i++) {
                    JSONObject obj = jsonArray.getJSONObject(i);
                    String key = obj.optString("title", "");
                    if (MENU_REGISTRY.containsKey(key) && !loadedKeys.contains(key)) {
                        list.add(new MenuItemOverflow(
                                key,
                                getIconResId(key), // Immer aktuelle Icon-ID!
                                obj.optBoolean("isSelected", true)
                        ));
                        loadedKeys.add(key);
                    }
                }
            } catch (JSONException e) {
                Log.e("MenuHelper", "Fehler beim Laden der Menüliste", e);
                list.clear();
                loadedKeys.clear();
            }
        }

        // Ergänzt alle Einträge, die noch nicht gespeichert waren (Erster Start ODER neue Punkte nach Update)
        boolean listModified = false;
        for (Map.Entry<String, MenuMeta> entry : MENU_REGISTRY.entrySet()) {
            if (!loadedKeys.contains(entry.getKey())) {
                list.add(new MenuItemOverflow(entry.getKey(), entry.getValue().iconResId, true));
                listModified = true;
            }
        }

        if (listModified) {
            saveMenuList(context, list);
        }

        if (!context.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_PRINTING)) {
            list.removeIf(item -> "menu_save_pdf".equals(item.getTitle()));
        }
        return list;
    }

    // Speichert nur noch Key + Auswahlstatus (keine veraltenden Resource-IDs mehr nötig)
    public static void saveMenuList(Context context, List<MenuItemOverflow> list) {
        if (list == null) return;
        SharedPreferences sp = context.getSharedPreferences(Settings_Menu.PREF_NAME, Context.MODE_PRIVATE);
        try {
            JSONArray jsonArray = new JSONArray();
            for (MenuItemOverflow item : list) {
                JSONObject obj = new JSONObject();
                obj.put("title", item.getTitle());
                obj.put("isSelected", item.isSelected());
                jsonArray.put(obj);
            }
            sp.edit().putString(Settings_Menu.KEY_LIST, jsonArray.toString()).apply();
        } catch (JSONException e) {
            Log.e("MenuHelper", "Fehler beim Speichern der Menüliste", e);
        }
    }
}
