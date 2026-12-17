package de.baumann.browser.fragment;

import static android.content.ContentValues.TAG;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;

import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Objects;

import de.baumann.browser.R;
import de.baumann.browser.activity.*;
import de.baumann.browser.browser.AdBlock;
import de.baumann.browser.preferences.BasePreferenceFragment;
import de.baumann.browser.view.NinjaWebView;

public class Fragment_settings extends BasePreferenceFragment implements SharedPreferences.OnSharedPreferenceChangeListener {

    private Preference sp_ad_block;
    private SharedPreferences sp;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.preference_setting, rootKey);
        Context context = requireContext();
        sp = PreferenceManager.getDefaultSharedPreferences(context);

        initSummary(getPreferenceScreen());
        updateStartTabIcon("start_tab", sp);
        Preference websiteView = findPreference("rokid_default_website_view");
        websiteView.setSummary(defaultWebsiteViewLabel());
        websiteView.setOnPreferenceClickListener(preference -> {
            String[] views = {getString(R.string.rokid_website_view_mobile), getString(R.string.rokid_website_view_desktop)};
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.rokid_default_website_view)
                    .setSingleChoiceItems(views, desktopByDefault() ? 1 : 0, (dialog, choice) -> {
                        sp.edit().putBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, choice == 1).apply();
                        preference.setSummary(defaultWebsiteViewLabel());
                        dialog.dismiss();
                    })
                    .show();
            return true;
        });

        sp_ad_block = findPreference("ab_hosts");
        if (sp_ad_block instanceof ListPreference listPref) {
            updateAdBlockSummary();
            listPref.setOnPreferenceChangeListener((preference, newValue) -> {
                if ("custom".equals(newValue.toString())) {
                    showCustomHostsDialog();
                    return false;
                }
                return true;
            });
        }

        setClick("rokid_about", AboutActivity.class);
        setClick("settings_profile", Settings_Profile.class);
        setClick("settings_menu", Settings_Menu.class);
        setClick("settings_filter", Settings_Filter.class);
        setClick("settings_data", Settings_Backup.class);
        setClick("settings_gesture", Settings_Gesture.class);
        setClick("settings_clear", Settings_Clear.class);
        setClick("edit_standard", Settings_ProfileList.class);
    }

    private boolean desktopByDefault() {
        return sp.getBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, false);
    }

    private int defaultWebsiteViewLabel() {
        return desktopByDefault() ? R.string.rokid_website_view_desktop : R.string.rokid_website_view_mobile;
    }

    private void setClick(String key, Class<?> cls) {
        Preference p = findPreference(key);
        if (p != null) p.setOnPreferenceClickListener(pref -> {
            startActivity(new Intent(getActivity(), cls));
            return false;
        });
    }

    private void initSummary(Preference p) {
        if (p instanceof PreferenceGroup pGrp) {
            for (int i = 0; i < pGrp.getPreferenceCount(); i++) {
                initSummary(pGrp.getPreference(i));
            }
        } else {
            try { updatePrefSummary(p); }
            catch (Exception e) { Log.i(TAG, "Settings:" + e); }
        }
    }

    private void updatePrefSummary(Preference p) {
        if (p == null) return;

        if (p instanceof EditTextPreference) {
            p.setSummaryProvider(pref -> {
                String text = ((EditTextPreference) pref).getText();
                if ("urlForPosting".equals(pref.getKey()) && (text == null || text.trim().isEmpty())) {
                    return getString(R.string.dialog_postOnWebsiteHint);
                }
                return (text == null || text.trim().isEmpty()) ? getString(R.string.toast_input_empty) : text;
            });
        }

        if (p instanceof ListPreference listPref) {
            if (p.getSummaryProvider() == null) p.setSummary(listPref.getEntry());

            if ("ab_hosts".equals(p.getKey())) {
                updateAdBlockSummary();
            }
        }

        ListPreference theme = findPreference("sp_theme");
        if (theme != null) theme.setEnabled(sp.getBoolean("useDynamicColor", false));

        ListPreference sp_search_engine = findPreference("sp_search_engine");
        if (sp_search_engine != null) {
            sp_search_engine.setEnabled(!sp.getBoolean("searchEngineSwitch", false));
        }
    }

    private void updateStartTabIcon(String key, SharedPreferences sharedPreferences) {
        if (!"start_tab".equals(key)) return;

        Preference myPref = findPreference(key);
        if (myPref != null) {
            int iconRes = switch (sharedPreferences.getString(key, "3")) {
                case "4" -> R.drawable.icon_history;
                case "5" -> R.drawable.icon_tab;
                default  -> R.drawable.icon_bookmark;
            };
            myPref.setIcon(iconRes);
        }
    }

    private void updateAdBlockSummary() {
        if (!isAdded()) return;
        String date = AdBlock.getHostsDate(requireContext());
        String prefix = date.isEmpty() ? "" : date + ":\n";

        if (sp_ad_block instanceof ListPreference listPref) {
            CharSequence entry = listPref.getEntry();
            String label = (entry != null) ? entry.toString() : sp.getString("ab_hosts", "");
            sp_ad_block.setSummary(prefix + label);
        } else if (sp_ad_block != null) {
            sp_ad_block.setSummary(date);
        }
    }

    private void showCustomHostsDialog() {
        Context context = requireContext();
        String currentUrl = sp.getString("ab_hosts", "");

        // 1. XML-Layout laden
        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_edit_text, null);
        TextInputEditText input = dialogView.findViewById(R.id.textInput);

        // 2. Eingabefeld konfigurieren
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setSingleLine(true);
        if (currentUrl.startsWith("http")) {
            input.setText(currentUrl);
            input.setSelection(currentUrl.length()); // Setzt den Cursor ans Ende der URL
        }

        // 3. Dialog mit dem geladenen View anzeigen
        new MaterialAlertDialogBuilder(context)
                .setTitle(sp_ad_block.getTitle())
                .setView(dialogView)
                .setPositiveButton(R.string.app_ok, (dialog, which) -> {
                    if (input.getText() != null) {
                        String customUrl = input.getText().toString().trim();
                        if (customUrl.startsWith("http://") || customUrl.startsWith("https://")) {
                            if (sp_ad_block instanceof ListPreference listPref) {
                                listPref.setValue(customUrl);
                            } else {
                                sp.edit().putString("ab_hosts", customUrl).apply();
                            }
                            updateAdBlockSummary();
                        }
                    }
                })
                .setNegativeButton(R.string.app_cancel, null)
                .show();
    }

    @Override
    public void onSharedPreferenceChanged(final SharedPreferences sharedPreferences, String key) {
        if (key == null) return;

        updatePrefSummary(findPreference(key));
        updateStartTabIcon(key, sharedPreferences);

        if ("sp_theme".equals(key) || "useDynamicColor".equals(key)) {
            sp.edit().putInt("restart_changed", 1).apply();
        }

        if ("searchEngineSwitch".equals(key)) {
            ListPreference searchPref = findPreference("sp_search_engine");
            if (searchPref != null) {
                searchPref.setEnabled(!sharedPreferences.getBoolean(key, false));
            }
        }

        if ("ab_hosts".equals(key)) {
            Context context = getActivity();
            if (context != null) {
                new AdBlock(context).triggerHostsDownload(context, this::updateAdBlockSummary);
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        Preference websiteView = findPreference("rokid_default_website_view");
        if (websiteView != null) websiteView.setSummary(defaultWebsiteViewLabel());
        Objects.requireNonNull(getPreferenceScreen().getSharedPreferences()).registerOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onPause() {
        super.onPause();
        Objects.requireNonNull(getPreferenceScreen().getSharedPreferences()).unregisterOnSharedPreferenceChangeListener(this);
    }
}
