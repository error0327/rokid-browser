package de.baumann.browser.browser;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;

import java.util.ArrayList;
import java.util.List;

import de.baumann.browser.database.RecordAction;
import de.baumann.browser.unit.HelperUtils;
import de.baumann.browser.database.RecordUnit;

public class ProfileList {

    private static final List<String> listStandard = new ArrayList<>();
    private final Context context;

    public ProfileList(Context context) {
        this.context = context;
        loadDomains(context);
    }

    private synchronized static void loadDomains(Context context) {
        RecordAction action = new RecordAction(context);
        action.open(false);
        listStandard.clear();
        listStandard.addAll(action.listDomains(RecordUnit.TABLE_STANDARD));
        action.close();
    }

    public boolean isWhite(String url) {
        for (String domain : listStandard) {
            if (url != null && HelperUtils.domain(url).equals(domain)) {
                return true;
            }
        }
        return false;
    }

    public synchronized void addDomain(String domain) {
        RecordAction action = new RecordAction(context);
        action.open(true);
        action.addDomain(domain, RecordUnit.TABLE_STANDARD);
        action.close();
        listStandard.add(domain);
    }

    private static final String[] SUFFIXES = {
            "_saveData", "_images", "_adBlock", "_tracking", "_location",
            "_fingerPrintProtection", "_cookies", "_cookiesThirdParty",
            "_deny_cookie_banners", "_javascript", "_javascriptPopUp",
            "_saveHistory", "_camera", "_microphone", "_dom", "_night", "_drm", "_desktop"
    };

    public void saveOverride(String domain, String suffix, boolean enabled) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor editor = prefs.edit();
        if (!listStandard.contains(domain)) {
            for (String key : SUFFIXES) {
                String standard = "profileStandard" + key;
                if (prefs.contains(standard)) editor.putBoolean(domain + key, prefs.getBoolean(standard, false));
            }
            addDomain(domain);
        }
        editor.putBoolean(domain + suffix, enabled).apply();
    }

    public boolean isSitePreference(String key) {
        for (String suffix : SUFFIXES) {
            if (key.endsWith(suffix) && listStandard.contains(key.substring(0, key.length() - suffix.length()))) return true;
        }
        return false;
    }

    private void clearOverrides(List<String> domains) {
        SharedPreferences.Editor editor = PreferenceManager.getDefaultSharedPreferences(context).edit();
        for (String domain : domains) {
            for (String suffix : SUFFIXES) editor.remove(domain + suffix);
        }
        editor.apply();
    }

    public synchronized void removeDomain(String domain) {
        RecordAction action = new RecordAction(context);
        action.open(true);
        action.deleteDomain(domain, RecordUnit.TABLE_STANDARD);
        action.close();
        if (listStandard.remove(domain)) clearOverrides(List.of(domain));
    }

    public synchronized void clearDomains() {
        RecordAction action = new RecordAction(context);
        action.open(true);
        action.clearTable(RecordUnit.TABLE_STANDARD);
        action.close();
        clearOverrides(listStandard);
        listStandard.clear();
    }

}
