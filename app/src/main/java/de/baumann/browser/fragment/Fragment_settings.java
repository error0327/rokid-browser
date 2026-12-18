package de.baumann.browser.fragment;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Objects;

import de.baumann.browser.R;
import de.baumann.browser.activity.*;
import de.baumann.browser.browser.AdBlock;
import de.baumann.browser.preferences.BasePreferenceFragment;
import de.baumann.browser.view.NinjaWebView;
import de.baumann.browser.view.KeyboardLanguage;

public class Fragment_settings extends BasePreferenceFragment implements SharedPreferences.OnSharedPreferenceChangeListener {

    private final androidx.activity.result.ActivityResultLauncher<Intent> clearData =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        // Rebuild cached checkbox and list values after a settings reset.
                        if (result.getResultCode() == android.app.Activity.RESULT_OK) requireActivity().recreate();
                    });
    private Preference sp_ad_block;
    private SharedPreferences sp;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.preference_setting, rootKey);
        Context context = requireContext();
        sp = PreferenceManager.getDefaultSharedPreferences(context);

        // Return to the same glasses controls the page menu uses.
        for (String key : new String[]{"rokid_default_website_view", "rokid_display_position",
                "rokid_page_zoom", "sp_fontSize", "rokid_voice_model", "rokid_timing_settings", "rokid_keyboard"}) {
            Preference row = Objects.requireNonNull(findPreference(key));
            row.setOnPreferenceClickListener(pref -> {
                requireActivity().setResult(android.app.Activity.RESULT_OK,
                        new Intent().putExtra(Settings_Activity.ACTION_KEY, key));
                requireActivity().finish();
                return true;
            });
        }
        Preference zoom = Objects.requireNonNull(findPreference("rokid_page_zoom"));
        zoom.setSummary(sp.getInt(NinjaWebView.PAGE_ZOOM, 100) + "%");
        Preference font = Objects.requireNonNull(findPreference("sp_fontSize"));
        font.setSummary(sp.getString("sp_fontSize", "100") + "%");
        Preference model = Objects.requireNonNull(findPreference("rokid_voice_model"));
        model.setSummary(de.baumann.browser.unit.WhisperModel.selected(sp).label);
        Preference keyboard = Objects.requireNonNull(findPreference("rokid_keyboard"));
        keyboard.setSummary(sp.getBoolean(KeyboardLanguage.FULL, false)
                ? R.string.rokid_full_keyboard : R.string.rokid_fast_swipe);

        sp_ad_block = findPreference("ab_hosts");
        if (sp_ad_block instanceof ListPreference listPref) {
            updateAdBlockSummary();
            listPref.setOnPreferenceChangeListener((preference, newValue) -> {
                if ("custom".equals(newValue.toString())) {
                    showCustomHostsDialog();
                    return false;
                }
                if (newValue.equals(sp.getString("ab_hosts", ""))) refreshHosts();
                return true;
            });
        }

        setClick("rokid_about", AboutActivity.class);
        setClick("settings_profile", Settings_Profile.class);
        setClick("settings_menu", Settings_Menu.class);
        Preference backup = Objects.requireNonNull(findPreference("settings_data"));
        backup.setVisible(hasDocumentPicker(Intent.ACTION_CREATE_DOCUMENT)
                && hasDocumentPicker(Intent.ACTION_OPEN_DOCUMENT));
        setClick("settings_data", Settings_Backup.class);
        Preference clear = Objects.requireNonNull(findPreference("settings_clear"));
        clear.setOnPreferenceClickListener(row -> {
            clearData.launch(new Intent(requireContext(), Settings_Clear.class));
            return true;
        });
        setClick("edit_standard", Settings_ProfileList.class);
    }

    private boolean hasDocumentPicker(String action) {
        var manager = requireContext().getPackageManager();
        for (String type : new String[]{"application/zip", "text/html"}) {
            Intent intent = new Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType(type);
            if (intent.resolveActivity(manager) == null) return false;
        }
        return true;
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

    private void updateAdBlockSummary() {
        if (!isAdded()) return;
        String date = AdBlock.getHostsDate(requireContext());
        String prefix = date.isEmpty() ? "" : date + ":\n";

        if (sp_ad_block instanceof ListPreference listPref) {
            CharSequence entry = listPref.getEntry();
            String label = (entry != null) ? entry.toString() : sp.getString("ab_hosts", "");
            sp_ad_block.setSummary(AdBlock.isCurrent(sp) ? prefix + label
                    : getString(R.string.rokid_list_pending, label));
        } else if (sp_ad_block != null) {
            sp_ad_block.setSummary(date);
        }
    }

    private void showCustomHostsDialog() {
        Context context = requireContext();
        String currentUrl = sp.getString("ab_hosts", "");

        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_edit_text, null);
        TextInputEditText input = dialogView.findViewById(R.id.textInput);

        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setSingleLine(true);
        if (currentUrl.startsWith("http")) {
            input.setText(currentUrl);
            input.setSelection(currentUrl.length());
        }

        input.setShowSoftInputOnFocus(false);
        var dialog = new MaterialAlertDialogBuilder(context, R.style.RokidDialog)
                .setTitle(sp_ad_block.getTitle())
                .setView(dialogView)
                .setPositiveButton(R.string.app_ok, null)
                .setNegativeButton(R.string.app_cancel, null)
                .show();
        dialog.getWindow().setGravity(android.view.Gravity.TOP);
        var ok = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
        ok.setOnClickListener(v -> {
            String url = String.valueOf(input.getText()).trim();
            android.net.Uri uri = android.net.Uri.parse(url);
            if (!("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                    || android.text.TextUtils.isEmpty(uri.getHost()) || url.contains(" ")) {
                input.setError(getString(R.string.rokid_list_url));
                input.post(input::performClick);
                return;
            }
            if (url.equals(sp.getString("ab_hosts", ""))) refreshHosts();
            else ((ListPreference) sp_ad_block).setValue(url);
            dialog.dismiss();
        });
        input.requestFocus();
        Runnable showKeyboard = () -> {
            if (!dialog.isShowing()) return;
            var info = new android.view.inputmethod.EditorInfo();
            var connection = input.onCreateInputConnection(info);
            if (connection == null) return;
            var keyboard = new de.baumann.browser.view.GlassesKeyboard(input, connection, info,
                    () -> dialog.isShowing() && input.hasFocus(), ok::performClick, null, () -> dialog.setOnKeyListener(null), () -> {});
            dialog.setOnKeyListener((window, key, event) -> keyboard.dispatch(event));
            dialog.setOnDismissListener(window -> keyboard.dismiss());
            keyboard.show(0);
        };
        input.setOnClickListener(view -> showKeyboard.run());
        input.post(showKeyboard);
    }

    private void refreshHosts() {
        sp_ad_block.setSummary(R.string.rokid_list_downloading);
        AdBlock.triggerHostsDownload(requireContext(), success -> {
            if (!isAdded()) return;
            if (success) updateAdBlockSummary();
            else sp_ad_block.setSummary(R.string.rokid_list_failed);
        });
    }

    @Override
    public void onSharedPreferenceChanged(final SharedPreferences sharedPreferences, String key) {
        if (key == null) return;

        if ("ab_hosts".equals(key) && isAdded()) refreshHosts();
        if ("ab_active_url".equals(key)) updateAdBlockSummary();
    }

    @Override
    public void onResume() {
        super.onResume();
        updateAdBlockSummary();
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
