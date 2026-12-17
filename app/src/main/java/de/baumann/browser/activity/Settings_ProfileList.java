package de.baumann.browser.activity;

import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.Objects;

import de.baumann.browser.R;
import de.baumann.browser.browser.ProfileList;
import de.baumann.browser.database.RecordAction;
import de.baumann.browser.database.RecordUnit;
import de.baumann.browser.unit.BrowserUnit;
import de.baumann.browser.unit.HelperUtils;
import de.baumann.browser.view.AdapterProfileList;

public class Settings_ProfileList extends GlassesSettingsActivity {

    private List<String> list;
    private ProfileList listStandard;
    private AdapterProfileList adapter;

    // Konstante für die Preference-Suffixe vermeidet doppelten Code
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTheme(R.style.LensBrowser);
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
        adapter.setOnDeleteClickListener((view, position, domain) ->
                confirmDelete(getString(R.string.rokid_delete_site, domain), () -> {
                    listStandard.removeDomain(domain);
                    list.remove(position);
                    adapter.notifyItemRemoved(position);
                    updateEmptyState();
                }));
        recyclerView.setAdapter(adapter);
        updateEmptyState();
    }

    private void updateEmptyState() {
        findViewById(R.id.sites_empty).setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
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
            if (!list.isEmpty()) confirmDelete(getString(R.string.rokid_delete_sites), () -> {
                listStandard.clearDomains();
                int count = list.size();
                list.clear();
                adapter.notifyItemRangeRemoved(0, count);
                updateEmptyState();
            });
            return true;
        }
        return true;
    }
}
