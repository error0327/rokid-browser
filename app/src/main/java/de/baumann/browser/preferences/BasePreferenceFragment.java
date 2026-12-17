package de.baumann.browser.preferences;

import android.os.Bundle;
import android.view.View;
import android.view.KeyEvent;
import de.baumann.browser.view.GlassesDirectionKeys;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import java.util.Objects;
import de.baumann.browser.R;

public class BasePreferenceFragment extends PreferenceFragmentCompat {

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {}

    @Override
    public void onDisplayPreferenceDialog(@NonNull Preference preference) {
        if (preference instanceof ListPreference listPref) {
            var dialog = new MaterialAlertDialogBuilder(requireContext(), R.style.RokidDialog)
                    .setTitle(listPref.getTitle())
                    .setNegativeButton(R.string.app_cancel, null)
                    .setSingleChoiceItems(listPref.getEntries(), listPref.findIndexOfValue(listPref.getValue()), (choice, index) -> {
                        String newValue = listPref.getEntryValues()[index].toString();
                        if (listPref.callChangeListener(newValue)) listPref.setValue(newValue);
                        choice.dismiss();
                    }).show();
            var keys = new GlassesDirectionKeys();
            var list = dialog.getListView();
            list.requestFocus();
            list.setSelection(Math.max(0, list.getCheckedItemPosition()));
            dialog.setOnKeyListener((ignored, code, event) -> {
                int direction = GlassesDirectionKeys.direction(event);
                if (direction == 0) return false;
                if (keys.take(event)) {
                    int position = list.getSelectedItemPosition();
                    if (position < 0) position = Math.max(0, list.getCheckedItemPosition());
                    list.setSelection(Math.max(0, Math.min(position + direction, list.getCount() - 1)));
                }
                return true;
            });
        } else if (preference instanceof EditTextPreference editPref) {
            View dialogView = View.inflate(requireContext(), R.layout.dialog_edit_text, null);
            TextInputEditText input = dialogView.findViewById(R.id.textInput);
            input.setText(editPref.getText());

            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(editPref.getTitle())
                    .setView(dialogView)
                    .setNegativeButton(R.string.app_cancel, null)
                    .setPositiveButton(R.string.app_ok, (d, i) -> {
                        String newValue = Objects.requireNonNull(input.getText()).toString();
                        if (editPref.callChangeListener(newValue)) editPref.setText(newValue);
                    }).show();
        } else {
            super.onDisplayPreferenceDialog(preference);
        }
    }
}