package de.baumann.browser.fragment;

import android.content.Context;
import android.os.Bundle;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceGroup;
import androidx.preference.CheckBoxPreference;
import de.baumann.browser.activity.Settings_Profile;
import de.baumann.browser.browser.ProfileList;
import java.util.Objects;
import de.baumann.browser.R;
import de.baumann.browser.browser.AdBlock;
import de.baumann.browser.browser.BannerBlock;
import de.baumann.browser.preferences.BasePreferenceFragment;

public class Fragment_settings_Profile extends BasePreferenceFragment implements SharedPreferences.OnSharedPreferenceChangeListener {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.preference_profile_standard, rootKey);
        String domain = requireActivity().getIntent().getStringExtra(Settings_Profile.DOMAIN);
        if (domain != null) {
            ProfileList sites = new ProfileList(requireContext());
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(requireContext());
            bindSite(getPreferenceScreen(), sites, prefs, domain);
        }
    }

    private void bindSite(PreferenceGroup group, ProfileList sites, SharedPreferences prefs, String domain) {
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            var row = group.getPreference(i);
            if (row instanceof PreferenceGroup children) bindSite(children, sites, prefs, domain);
            if (!(row instanceof CheckBoxPreference box)) continue;
            String suffix = box.getKey().substring("profileStandard".length());
            // Opening the screen alone must not save a site or change global defaults.
            box.setPersistent(false);
            box.setChecked(prefs.getBoolean(domain + suffix, box.isChecked()));
            box.setOnPreferenceChangeListener((preference, value) -> {
                sites.saveOverride(domain, suffix, (boolean) value);
                return true;
            });
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        // Da standardmäßige Java-Asserts auf Android-Geräten im Release-Build ignoriert werden,
        // fangen wir einen potenziellen Null-Key direkt durch die umgedrehte String-Prüfung ab.
        if (key == null) return;
        // Einmalig den Context holen und auf null prüfen (verhindert Abstürze beim Schließen des Fragments)
        Context context = getActivity();
        if (context == null) return;
        // 1. Trigger für den AdBlocker
        if (key.endsWith("_adBlock") && sp.getBoolean(key, false)) {
            new AdBlock(context);
        }
        // 2. Trigger für den Cookie-Banner-Blocker (Korrektur: Null-Safe & Yoda-Condition)
        if (key.endsWith("_deny_cookie_banners") && sp.getBoolean(key, false)) {
            BannerBlock.init(context);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        Objects.requireNonNull(getPreferenceScreen().getSharedPreferences()).registerOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onPause() {
        super.onPause();
        Objects.requireNonNull(getPreferenceScreen().getSharedPreferences()).unregisterOnSharedPreferenceChangeListener(this);
    }
}