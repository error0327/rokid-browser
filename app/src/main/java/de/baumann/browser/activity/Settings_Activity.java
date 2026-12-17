package de.baumann.browser.activity;

import android.net.Uri;
import android.os.Bundle;
import android.view.FocusFinder;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import java.util.Objects;

import de.baumann.browser.R;
import de.baumann.browser.fragment.Fragment_settings;
import de.baumann.browser.unit.BrowserUnit;
import de.baumann.browser.unit.HelperUtils;
import de.baumann.browser.view.GlassesDirectionKeys;

public class Settings_Activity extends AppCompatActivity {

    private final GlassesDirectionKeys directionKeys = new GlassesDirectionKeys();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        HelperUtils.initTheme(this);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings);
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
    public boolean dispatchKeyEvent(KeyEvent event) {
        int step = GlassesDirectionKeys.direction(event);
        if (step == 0) return super.dispatchKeyEvent(event);
        if (directionKeys.take(event)) {
            int direction = step < 0 ? View.FOCUS_UP : View.FOCUS_DOWN;
            View focus = getCurrentFocus();
            View next = focus == null
                    ? FocusFinder.getInstance().findNextFocus((ViewGroup) getWindow().getDecorView(), null, direction)
                    : focus.focusSearch(direction);
            if (next != null) next.requestFocus(direction);
        }
        return true;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_help, menu);
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem menuItem) {
        int id = menuItem.getItemId(); // OPTIMIERUNG: ID einmalig auslesen

        if (id == android.R.id.home) {
            finish();
        } else if (id == R.id.menu_help) {
            Uri webpage = Uri.parse("https://codeberg.org/Gaukler_Faun/FOSS_Browser/wiki/Browser-settings");
            BrowserUnit.intentURL(this, webpage);
        }
        return true;
    }
}
