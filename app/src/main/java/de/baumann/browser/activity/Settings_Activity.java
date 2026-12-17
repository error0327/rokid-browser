package de.baumann.browser.activity;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.FrameLayout;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.widget.Toolbar;

import java.util.Objects;

import de.baumann.browser.R;
import de.baumann.browser.fragment.Fragment_settings;
import de.baumann.browser.unit.HelperUtils;

public class Settings_Activity extends GlassesSettingsActivity {

    public static final String ACTION_KEY = "browser_setting";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setTheme(R.style.LensBrowser);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings);
        getWindow().setBackgroundDrawableResource(android.R.color.black);
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        Objects.requireNonNull(getSupportActionBar()).setDisplayHomeAsUpEnabled(true);

        FrameLayout content_frame = findViewById(R.id.content_frame);
        View scrollDividerTop = findViewById(R.id.scrollDividerTop);
        View scrollDividerBottom = findViewById(R.id.scrollDividerBottom);
        assert scrollDividerTop != null;
        assert scrollDividerBottom != null;
        HelperUtils.setupDialogDividers(content_frame, scrollDividerTop, scrollDividerBottom);

        // OPTIMIERUNG: commit() reicht aus, da es sich um das initiale Laden im onCreate handelt
        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.content_frame, new Fragment_settings())
                    .commit();
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem menuItem) {
        int id = menuItem.getItemId(); // OPTIMIERUNG: ID einmalig auslesen

        if (id == android.R.id.home) {
            finish();
        }
        return true;
    }
}
