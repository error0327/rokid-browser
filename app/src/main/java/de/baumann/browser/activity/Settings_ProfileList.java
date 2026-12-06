package de.baumann.browser.activity;

import static android.content.ContentValues.TAG;

import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;

import java.util.List;
import java.util.Objects;

import de.baumann.browser.R;
import de.baumann.browser.browser.ProfileList;
import de.baumann.browser.database.RecordAction;
import de.baumann.browser.database.RecordUnit;
import de.baumann.browser.unit.BrowserUnit;
import de.baumann.browser.unit.HelperUtils;
import de.baumann.browser.view.AdapterProfileList;
import de.baumann.browser.view.CatToast;

public class Settings_ProfileList extends AppCompatActivity {

    private List<String> list;
    private ProfileList listStandard;
    private AdapterProfileList adapter;

    // Konstante für die Preference-Suffixe vermeidet doppelten Code
    private static final String[] PREF_SUFFIXES = {
            "_saveData", "_images", "_adBlock", "_trackingULS", "_location",
            "_fingerPrintProtection", "_cookies", "_cookiesThirdParty",
            "_deny_cookie_banners", "_javascript", "_javascriptPopUp",
            "_saveHistory", "_camera", "_microphone", "_dom", "_night",
            "_drm", "_desktop"
    };

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        HelperUtils.initTheme(this);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings_menu);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        Objects.requireNonNull(getSupportActionBar()).setDisplayHomeAsUpEnabled(true);

        RecyclerView recyclerView = findViewById(R.id.recyclerViewSettings);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        View scrollDividerTop = findViewById(R.id.scrollDividerTop);
        View scrollDividerBottom = findViewById(R.id.scrollDividerBottom);
        assert scrollDividerTop != null;
        assert scrollDividerBottom != null;
        HelperUtils.setupDialogDividers(recyclerView, scrollDividerTop, scrollDividerBottom);

        listStandard = new ProfileList(this);
        RecordAction action = new RecordAction(this);
        action.open(false);
        list = action.listDomains(RecordUnit.TABLE_STANDARD);
        action.close();

        adapter = new AdapterProfileList(list);
        adapter.setOnDeleteClickListener((view, position, domain) -> {
            Snackbar snackbarDelete = Snackbar.make(view, R.string.hint_database, Snackbar.LENGTH_SHORT);
            HelperUtils.makeSnackbarRound(snackbarDelete);

            snackbarDelete.setAction(getString(R.string.app_ok), v2 -> {
                try {
                    // 1. Aus der Datenbank entfernen
                    listStandard.removeDomain(domain);

                    // 2. Aktuellen Index prüfen und aus Liste entfernen
                    int currentIndex = list.indexOf(domain);
                    if (currentIndex != -1) {
                        list.remove(currentIndex);
                        adapter.notifyItemRemoved(currentIndex);
                    }

                    // 3. SharedPreferences kompakt in einer Schleife löschen
                    SharedPreferences.Editor editor = PreferenceManager.getDefaultSharedPreferences(this).edit();
                    for (String suffix : PREF_SUFFIXES) {
                        editor.remove(domain + suffix);
                    }
                    editor.apply();

                    CatToast.show(Settings_ProfileList.this, R.string.app_done, 1);
                } catch (Exception e) {
                    Log.i(TAG, "deleteEntry: " + e);
                }
            });
            snackbarDelete.show();
        });

        recyclerView.setAdapter(adapter);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_list_profile, menu);
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem menuItem) {
        if (menuItem.getItemId() == android.R.id.home) {
            finish();
        } else if (menuItem.getItemId() == R.id.menu_help) {
            Uri webpage = Uri.parse("https://codeberg.org/Gaukler_Faun/FOSS_Browser/wiki/Saved-websites");
            BrowserUnit.intentURL(this, webpage);
        } else if (menuItem.getItemId() == R.id.menu_delete_list) {
            View rootView = findViewById(R.id.rootView);
            Snackbar snackbarDelete = Snackbar.make(rootView, R.string.hint_database, Snackbar.LENGTH_SHORT);
            HelperUtils.makeSnackbarRound(snackbarDelete);
            snackbarDelete.setAction(getString(R.string.app_ok), v2 -> {
                try {
                    // 1. SharedPreferences bereinigen
                    SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(this);
                    SharedPreferences.Editor editor = sp.edit();

                    for (String key : sp.getAll().keySet()) {
                        if (key != null && key.startsWith("default")) {
                            continue;
                        }
                        for (String suffix : PREF_SUFFIXES) {
                            if (key != null && key.endsWith(suffix)) {
                                editor.remove(key);
                                break;
                            }
                        }
                    }
                    editor.apply();

                    // 2. Datenbank leeren
                    listStandard.clearDomains();

                    // 3. Lokale Liste leeren & UI aktualisieren
                    int oldSize = list.size();
                    list.clear();
                    if (adapter != null) {
                        adapter.notifyItemRangeRemoved(0, oldSize);
                    }
                    CatToast.show(this, R.string.app_done, 1);
                } catch (Exception e) {
                    Log.i(TAG, "clearAllFromMenu: " + e);
                }
            });
            snackbarDelete.show();
            return true;
        }
        return true;
    }
}
