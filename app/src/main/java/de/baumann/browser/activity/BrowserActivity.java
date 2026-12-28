package de.baumann.browser.activity;

import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import de.baumann.browser.view.GlassesKeyboard;
import de.baumann.browser.view.KeyboardLanguage;
import de.baumann.browser.view.GlassesMouse;
import de.baumann.browser.view.GlassesDirectionKeys;
import de.baumann.browser.view.GlassesPageNavigation;
import de.baumann.browser.view.GlassesPointer;
import java.util.Locale;

import static android.content.ContentValues.TAG;
import static android.os.Build.VERSION.SDK_INT;
import static android.os.Build.VERSION_CODES.TIRAMISU;
import static android.view.View.GONE;
import static android.view.View.INVISIBLE;
import static android.view.View.VISIBLE;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.app.DownloadManager;
import android.app.NotificationManager;
import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;

import android.util.Log;
import android.view.Gravity;
import android.view.GestureDetector;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebBackForwardList;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.widget.NestedScrollView;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.badge.BadgeUtils;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

import de.baumann.browser.R;
import de.baumann.browser.browser.AdBlock;
import de.baumann.browser.browser.AlbumController;
import de.baumann.browser.browser.BannerBlock;
import de.baumann.browser.browser.BrowserContainer;
import de.baumann.browser.browser.BrowserController;
import de.baumann.browser.browser.ProfileList;
import de.baumann.browser.browser.NinjaDownloadListener;
import de.baumann.browser.browser.NinjaWebViewClient;
import de.baumann.browser.database.FaviconHelper;
import de.baumann.browser.database.Record;
import de.baumann.browser.database.RecordAction;
import de.baumann.browser.database.RecordUnit;
import de.baumann.browser.unit.CustomItemsUtils;
import de.baumann.browser.unit.HelperUtils;
import de.baumann.browser.unit.MenuHelper;
import de.baumann.browser.unit.TrackingUtils;
import de.baumann.browser.view.AdapterTabs;
import de.baumann.browser.view.CatToast;
import de.baumann.browser.view.DialogCustomRedirects;
import de.baumann.browser.unit.BrowserUnit;
import de.baumann.browser.unit.OfflineVoiceSearch;
import de.baumann.browser.unit.WhisperModel;
import de.baumann.browser.unit.DeleteUtils;
import de.baumann.browser.unit.PermissionCallback;
import de.baumann.browser.unit.PermissionUtils;
import de.baumann.browser.view.AdapterCustomList;
import de.baumann.browser.view.AdapterMenuOverflow;
import de.baumann.browser.view.AdapterSearch;
import de.baumann.browser.view.AdapterMenu;
import de.baumann.browser.view.MenuItem;
import de.baumann.browser.view.MenuItemOverflow;
import de.baumann.browser.view.NinjaWebView;
import de.baumann.browser.view.AdapterRecord;
import de.baumann.browser.view.SwipeTouchListener;
import de.baumann.browser.view.DialogWebsiteInfo;

public class BrowserActivity extends AppCompatActivity implements BrowserController {

    // ==========================================
    // UI VIEWS & LAYOUTS
    // ==========================================
    private LinearLayout appBar;
    private LinearLayout appBar_buttons;
    private TextView appBar_title;
    private View contentView;
    private View customView;
    private FrameLayout contentFrame;
    private FrameLayout fullscreenHolder;
    private BottomNavigationView bottom_navigation;
    private CircularProgressIndicator progressBar;
    private RecyclerView recyclerViewTabs;

    // Listen & Adapter

    private RecyclerView list_search;
    private AdapterRecord adapter;
    private AdapterSearch adapterSearch;
    private AdapterTabs adapterTabRecycling;

    // Eingabefelder (Suche)
    private TextInputEditText search_input;
    private EditText searchOnSiteInput;
    private GlassesKeyboard glassesKeyboard;
    private static final String GOOGLE_HOME = "https://www.google.com/";
    private enum BrowserTarget { ADDRESS, MICROPHONE, MENU, BACK, REFRESH, MOUSE, FULL_SCREEN_BUTTON, SCROLL, FULL_PAGE }
    private BrowserTarget browserTarget = BrowserTarget.ADDRESS;
    private GlassesMouse glassesMouse;
    private int mouseSwipeDirection;
    private boolean pageTouchActive, pageTouchHeld;
    private boolean revealTouch;
    private long revealNotificationUntil;
    private long revealTapDown = -1;
    private long lastPageTouch;
    private float pageTouchX, pageTouchY;
    private boolean rokidTouchpad;
    private BroadcastReceiver downloadReceiver;
    private GestureDetector pageGestures;
    private long pendingPageKeyUp = -1;
    private int pendingPageKeyCode;
    private static final int MAX_DISPLAY_OFFSET_DP = 32;
    private static final int DISPLAY_STEP_DP = 4;
    private int displayOffset;
    private int displayLimit = MAX_DISPLAY_OFFSET_DP;
    private int originalDisplayOffset;
    private static final String PIN_TOOLBAR = "glasses_pin_toolbar";
    private static final String SCREEN_AWAKE_SECONDS = "glasses_screen_awake_seconds";
    private static final String VOICE_TIMEOUT_SECONDS = "glasses_voice_timeout_seconds";
    private static final int[] SCREEN_TIMEOUT_OPTIONS = {0, 5, 10, 15, 20, 30, 45, 60, -1};
    private static final int[] VOICE_TIMEOUT_OPTIONS = {5, 10, 15, 20};
    private final Handler screenHandler = new Handler(Looper.getMainLooper());
    private final Runnable confirmPageKeyClick = () -> {
        pendingPageKeyUp = -1;
        clickPage();
    };
    private final Runnable enterDisplayIdle = this::showIdleScreen;
    private final Runnable releasePlaybackHold = this::refreshScreenTimeout;
    private Dialog idleScreen;
    private boolean fullPage;
    private boolean adjustingDisplay;
    private final GlassesDirectionKeys directionKeys = new GlassesDirectionKeys();
    private RelativeLayout searchOnSiteLayout;

    // Tasten (Buttons) & Zubehör
    private ImageButton fab_overview;
    private FloatingActionButton fab_menu;
    private BadgeDrawable badgeDrawable;

    // Dialoge
    private AlertDialog dialogOverview;
    private AlertDialog dialog_overflow;
    private AlertDialog dialogSearch;
    private AlertDialog dialogCustomSearches;
    private View dialogViewSearch;

    // ==========================================
    // ANWENDUNGS-KONTROLLE & SYSTEM (CORE)
    // ==========================================
    private Activity activity;
    private SharedPreferences sp;
    private ProfileList listStandard;
    private AlbumController currentAlbumController;
    private String overViewTab;

    private long newIcon;
    private long filterBy;
    private boolean filter;
    private static final String RECOVERY_PENDING = "tabRecoveryPending";
    private static final long RECOVERY_STABLE_MS = 30_000L;
    private static boolean browserCreatedInProcess;
    private boolean restoredOnLaunch;
    private final Runnable finishRecovery = () -> {
        if (!isFinishing() && !isDestroyed()) {
            sp.edit().remove(RECOVERY_PENDING).apply();
        }
    };
    private boolean wasKilledBySystem;

    @SuppressLint("StaticFieldLeak")
    private static Context context;

    @SuppressLint("StaticFieldLeak")
    private static NinjaWebView ninjaWebView;

    public static Context getAppContext() {
        return context;
    }

    // ==========================================
    // BERECHTIGUNGEN (PERMISSIONS)
    // ==========================================
    private PermissionCallback activeCallback;

    private final ActivityResultLauncher<Intent> settingsLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null || ninjaWebView == null) return;
                String key = result.getData().getStringExtra(Settings_Activity.ACTION_KEY);
                if (key == null) return;
                switch (key) {
                    case "rokid_display_position" -> beginDisplayAdjustment();
                    case "rokid_default_website_view" -> showWebsiteViewChoices();
                    case "rokid_page_zoom" -> showPageZoom();
                    case "rokid_voice_model" -> showVoiceModelChoices();
                    case "rokid_timing_settings" -> showTimingSettings();
                    case "rokid_keyboard" -> showKeyboardSettings();
                    case "sp_fontSize" -> showTextSizes();
                }
            });

    private final ActivityResultLauncher<String> locationLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), isGranted -> handleSystemResult(isGranted, "Standort"));

    private final ActivityResultLauncher<String> cameraLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), isGranted -> handleSystemResult(isGranted, "Kamera"));

    private final ActivityResultLauncher<String> microphoneLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), isGranted -> handleSystemResult(isGranted, "Mikrofon"));

    // Universelle Hilfsmethode für alle 3 Berechtigungen
    private void checkAndRequestPermission(final boolean isAllowedInProfile, final String name, final PermissionUtils.PermissionType type, final ActivityResultLauncher<String> launcher, final PermissionCallback callback) {
        if (isAllowedInProfile) {
            if (PermissionUtils.hasPermission(this, type)) {
                callback.onPermissionResult(true);
            } else {
                activeCallback = callback;
                launcher.launch(PermissionUtils.getManifestString(type));
            }
        } else {
            callback.onPermissionResult(false);
            String text = name + ": " + getString(R.string.permission_disabled);
            CatToast.show(context, text, 2);
        }
    }

    public void requestLocationPermission(final PermissionCallback callback) {
        boolean allowed = ninjaWebView != null && ninjaWebView.location;
        checkAndRequestPermission(allowed, getString(R.string.setting_title_location), PermissionUtils.PermissionType.LOCATION, locationLauncher, callback);
    }

    public void requestCameraPermission(final PermissionCallback callback) {
        boolean allowed = ninjaWebView != null && ninjaWebView.camera;
        checkAndRequestPermission(allowed, getString(R.string.permission_camera), PermissionUtils.PermissionType.CAMERA, cameraLauncher, callback);
    }

    public void requestMicrophonePermission(final PermissionCallback callback) {
        boolean allowed = ninjaWebView != null && ninjaWebView.micro;
        checkAndRequestPermission(allowed, getString(R.string.permission_mic), PermissionUtils.PermissionType.MICROPHONE, microphoneLauncher, callback);
    }

    private void handleSystemResult(final boolean isGranted, final String name) {
        if (null != activeCallback) {
            activeCallback.onPermissionResult(isGranted);
            activeCallback = null;
        }
        if (!isGranted) {
            String text = name + ": " + getString(R.string.app_permission);
            CatToast.show(context, text, 2);
        }
    }


    // ==========================================
    // FILE CHOOSER & FOTO-DATEIEN
    // ==========================================
    private ValueCallback<Uri[]> filePathCallback; // Unverändert gelassen, falls extern genutzt
    private ValueCallback<Uri[]> mFilePathCallback;
    private Uri cameraPhotoUri;
    private File currentPhotoFile;
    private ActivityResultLauncher<String> requestCameraPermissionLauncher;
    private ActivityResultLauncher<String> requestVoicePermissionLauncher;
    private java.util.function.Consumer<Boolean> onVoicePermissionResult;
    private OfflineVoiceSearch voiceSearch;
    private androidx.appcompat.app.AlertDialog voiceSearchDialog;
    private GlassesKeyboard dictationKeyboard;
    private boolean reviewingVoiceSearch;

    private final ActivityResultLauncher<Intent> fileChooserLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (null == mFilePathCallback) return;
                Uri[] results = null;
                if (Activity.RESULT_OK == result.getResultCode() && null != cameraPhotoUri) {
                    if (null != currentPhotoFile && currentPhotoFile.exists() && 0 < currentPhotoFile.length()) {
                        results = new Uri[]{cameraPhotoUri};
                    }
                }
                if (null == results && Activity.RESULT_OK == result.getResultCode() && null != result.getData()) {
                    Intent data = result.getData();
                    if (null != data.getData()) {
                        results = new Uri[]{data.getData()};
                    } else if (null != data.getClipData()) {
                        int count = data.getClipData().getItemCount();
                        results = new Uri[count];
                        for (int i = 0; i < count; i++) {
                            results[i] = data.getClipData().getItemAt(i).getUri();
                        }
                    }
                }
                mFilePathCallback.onReceiveValue(null != results ? results : new Uri[0]);
                mFilePathCallback = null;
                currentPhotoFile = null;
            }
    );

    // ==========================================
    // EIGENE HILFSKLASSEN & METHODEN
    // ==========================================
    private AlbumController nextAlbumController(final boolean next) {
        final List<AlbumController> list = BrowserContainer.list();
        if (list.size() <= 1) return currentAlbumController;

        int index = list.indexOf(currentAlbumController);
        int offset = next ? 1 : -1;
        int nextIndex = Math.floorMod(index + offset, list.size());

        return list.get(nextIndex);
    }

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        getDelegate().setLocalNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES);
        super.onCreate(savedInstanceState);

        // 1. Basis-Initialisierungen & Themes
        activity = this;
        context = this;
        sp = PreferenceManager.getDefaultSharedPreferences(context);
        displayOffset = sp.getInt("glasses_display_offset", 0);
        final String hardware = (Build.MANUFACTURER + " " + Build.MODEL + " " + Build.PRODUCT)
                .toLowerCase(Locale.ROOT);
        rokidTouchpad = hardware.contains("rokid") || hardware.contains("rv101");
        pageGestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent event) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent event) {
                clickPage();
                return true;
            }
            @Override public boolean onDoubleTapEvent(MotionEvent event) {
                // The second touch can start close to a tap and turn into a swipe.
                if (event.getActionMasked() == MotionEvent.ACTION_UP && !pageTouchHeld
                        && event.getEventTime() - event.getDownTime() < ViewConfiguration.getLongPressTimeout()) {
                    int slop = android.view.ViewConfiguration.get(BrowserActivity.this).getScaledTouchSlop();
                    if (Math.hypot(event.getX() - pageTouchX, event.getY() - pageTouchY) <= slop) {
                        handlePageDoubleTap();
                    }
                }
                return true;
            }
            @Override public void onLongPress(MotionEvent event) {
                if (isToolbarMouseActive()) return;
                pageTouchHeld = true;
                if (!isFinishing() && hasWindowFocus()) holdBrowserControls();
            }
        });

        // Filters must see their defaults even on the very first launch.
        androidx.preference.PreferenceManager.setDefaultValues(context, R.xml.preference_profile_standard, true);
        BannerBlock.init(context);
        new AdBlock(context);
        setTheme(R.style.LensBrowser);

        // Standard-Werte für diesen App-Start gebündelt setzen
        SharedPreferences.Editor editor = sp.edit()
                .putInt("restart_changed", 0)
                .putString("openBackground_dialog", "show")
                .putBoolean("http_dialog", true);

        if (sp.getBoolean("sp_standard_restart", false)) editor.putString("profile", "profileStandard");
        editor.apply();

        // Start-Tab festlegen
        overViewTab = switch (Objects.requireNonNullElse(sp.getString("start_tab", "3"), "3")) {
            case "4" -> getString(R.string.album_title_history);
            case "5" -> getString(R.string.album_title_tab);
            default  -> getString(R.string.album_title_bookmarks);
        };

        // 3. UI-Layout & Kantenloses Design (Edge-to-Edge)
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        contentFrame = findViewById(R.id.main_content);
        glassesMouse = new GlassesMouse(contentFrame);
        getWindow().setBackgroundDrawableResource(android.R.color.black);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        View hud = findViewById(R.id.main);
        hud.setBackgroundColor(Color.BLACK);
        hud.setDefaultFocusHighlightEnabled(false);
        contentFrame.setDefaultFocusHighlightEnabled(false);
        WindowCompat.getInsetsController(getWindow(), hud).hide(WindowInsetsCompat.Type.systemBars());

        ViewCompat.setOnApplyWindowInsetsListener(hud, (v, insets) -> {
            applyDisplayInsets(v, insets);
            return insets;
        });
        hud.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (bottom - top != oldBottom - oldTop) view.requestApplyInsets();
        });
        configureDisplaySlider();

        // 4. Launcher & Dialoge initialisieren
        requestCameraPermissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), this::startCustomFileChooser);
        voiceSearch = new OfflineVoiceSearch(this);
        requestVoicePermissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            var callback = onVoicePermissionResult;
            onVoicePermissionResult = null;
            if (callback != null) callback.accept(granted);
        });

        // Dialog: Übersicht
        final MaterialAlertDialogBuilder builderOverview = new MaterialAlertDialogBuilder(context);
        final View dialogViewOverview = View.inflate(context, R.layout.dialog_overview, null);
        builderOverview.setView(dialogViewOverview);
        dialogOverview = builderOverview.create();
        bottom_navigation = dialogViewOverview.findViewById(R.id.bottom_navigation);
        Objects.requireNonNull(dialogOverview.getWindow()).setGravity(Gravity.BOTTOM);
        dialogOverview.create();

        // Dialog: Suche
        final MaterialAlertDialogBuilder builderSearch = new MaterialAlertDialogBuilder(context, R.style.RokidDialog);
        dialogViewSearch = View.inflate(context, R.layout.dialog_search, null);
        builderSearch.setView(dialogViewSearch);
        dialogSearch = builderSearch.create();
        Objects.requireNonNull(dialogSearch.getWindow()).setGravity(Gravity.BOTTOM);
        dialogSearch.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialogSearch.getWindow().addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        dialogSearch.getWindow().setBackgroundDrawableResource(android.R.color.black);
        dialogSearch.setOnKeyListener((dialog, key, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN) refreshScreenTimeout();
            return glassesKeyboard != null && (event.getFlags() & KeyEvent.FLAG_SOFT_KEYBOARD) == 0
                    && glassesKeyboard.dispatch(event);
        });
        dialogSearch.setOnDismissListener(dialog -> {
            closeGlassesKeyboard();
            reviewingVoiceSearch = false;
            if (getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                refreshScreenTimeout();
            }
        });
        dialogSearch.create();

        // 5. Download Receiver (Hier ist dein stabiler Snackbar-Code!)
        downloadReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(final Context context, final Intent intent) {
                final String text = context.getString(R.string.app_done) + ". " + context.getString(R.string.menu_download) + "?";
                CatToast.show(context, text, 1);
            }
        };

        final int flag = TIRAMISU <= Build.VERSION.SDK_INT ? Context.RECEIVER_EXPORTED : 0;
        registerReceiver(downloadReceiver, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), flag);

        // 6. Komponenten-Inits
        HelperUtils.AppColors.init(activity);
        initOmniBox();
        initSearchOnSite();
        initOverview();
        hideSearch();

        // Android can supply saved state when rebuilding a task in a new process.
        // Skip the exit check only for recreation within the same process.
        if (savedInstanceState == null || !browserCreatedInProcess) {
            browserCreatedInProcess = true;
            wasKilledBySystem = !sp.getBoolean("wasClosedCleanly", true);
            sp.edit().putBoolean("wasClosedCleanly", false).apply();
        }

        // An existing task can carry the old VIEW intent as well as the saved tabs.
        // New external links are delivered separately through onNewIntent.
        if (wasKilledBySystem && savedInstanceState != null) getIntent().setAction("");
        if (wasKilledBySystem && sp.getBoolean(RECOVERY_PENDING, false)) {
            // A second process death during recovery: don't start any of the
            // suspect tabs, including background tabs, on this launch or the next.
            sp.edit().remove(RECOVERY_PENDING).remove("openTabs").remove("restoreOnRestart").commit();
        } else if (shouldKeepTabs()) {
            final String saveDefaultProfile = sp.getString("profile", "profileStandard");
            final List<String> savedTabs = loadOpenedTabs();

            if (!savedTabs.isEmpty() && beginTabRestore()) {
                restoredOnLaunch = true;
                final String appName = getString(R.string.app_name);
                for (String url : savedTabs) {
                    addAlbum(appName, url, BrowserContainer.size() < 1);
                }
            }

            sp.edit()
                    .putString("profile", saveDefaultProfile)
                    .putBoolean("restoreOnRestart", false)
                    .apply();
        }

        // 8. Zurück-Taste (OnBackPressed) Handler für moderne Geräte
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleGlassesBack();
            }
        });
    }

    private boolean beginTabRestore() {
        if (!wasKilledBySystem) return true;
        // Persist the guard before the first WebView can load a failing page.
        // If storage is unavailable, skip automatic recovery.
        return sp.edit().putBoolean(RECOVERY_PENDING, true).commit();
    }

    private boolean shouldKeepTabs() {
        return ((sp.getBoolean("sp_restoreTabs", true) && wasKilledBySystem)
                || sp.getBoolean("sp_reloadTabs", false)
                || sp.getBoolean("restoreOnRestart", false));
    }

    private List<String> loadOpenedTabs() {
        List<String> tabs = new ArrayList<>();
        String raw = sp.getString("openTabs", null);
        if (raw == null || raw.isEmpty()) return tabs;

        try {
            JSONArray jsonArray = new JSONArray(raw);
            for (int i = 0; i < jsonArray.length(); i++) {
                String url = jsonArray.optString(i);
                if (!url.isEmpty()) {
                    tabs.add(url);
                }
            }
        } catch (JSONException e) {
            // Fallback, falls ein Nutzer noch das alte "‚‗‚"-Format gespeichert hat
            Collections.addAll(tabs, TextUtils.split(raw, "‚‗‚"));
        }
        return tabs;
    }

    private void handleGlassesBack() {
        if (adjustingDisplay) finishDisplayAdjustment(false);
        else if (glassesKeyboard != null) closeGlassesKeyboard();
        else if (customView != null || fullscreenHolder != null || searchOnSiteLayout.isShown()) goToPreviousPage();
        else if (isToolbarMouseActive()) toggleGlassesMouse();
        else if (browserTarget == BrowserTarget.SCROLL || browserTarget == BrowserTarget.FULL_PAGE) {
            selectBrowserTarget(BrowserTarget.ADDRESS);
        }
        else exitBrowser();
    }

    private void handlePageDoubleTap() {
        if (!hasWindowFocus() || isFinishing() || ninjaWebView == null) return;
        if (adjustingDisplay || searchOnSiteLayout.isShown() || glassesKeyboard != null) {
            handleGlassesBack();
        } else if (fullPage) {
            selectBrowserTarget(BrowserTarget.MENU);
        } else if (glassesMouse.isActive()) {
            glassesMouse.stop();
            selectBrowserTarget(BrowserTarget.ADDRESS);
        } else {
            exitBrowser();
        }
    }

    private void clickPage() {
        if (isFinishing() || !hasWindowFocus() || glassesKeyboard != null || ninjaWebView == null) return;
        if (glassesMouse.isActive()) glassesMouse.click(ninjaWebView);
        else tapPage();
    }

    private void goToPreviousPage() {
        if (fullscreenHolder != null || customView != null) {
            onHideCustomView();
            return;
        }
        if (searchOnSiteLayout.getVisibility() == VISIBLE) {
            searchOnSiteInput.setText("");
            searchOnSiteLayout.setVisibility(GONE);
            ninjaWebView.clearMatches();
            appBar.setVisibility(VISIBLE);
            selectBrowserTarget(BrowserTarget.SCROLL);
            return;
        }
        if (ninjaWebView == null) return;
        if (ninjaWebView.canGoBack()) ninjaWebView.goBack();
        else if (hasParentTab()) showAlbum(ninjaWebView.getPredecessor());
        else selectBrowserTarget(BrowserTarget.ADDRESS);
    }

    private boolean hasParentTab() {
        AlbumController parent = ninjaWebView.getPredecessor();
        return parent != null && BrowserContainer.indexOf(parent) >= 0;
    }

    @SuppressLint("GestureBackNavigation")
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) refreshScreenTimeout();
        if ((event.getFlags() & KeyEvent.FLAG_SOFT_KEYBOARD) != 0) return super.dispatchKeyEvent(event);
        if (glassesKeyboard != null && glassesKeyboard.dispatch(event)) return true;
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                cancelPageGesture(event.getEventTime());
                InputDevice source = event.getDevice();
                // The Rokid touchpad reports its own double-tap as a single Back key.
                if (source != null && source.getName().startsWith("ROKID,PSOC-TP")) handlePageDoubleTap();
                else handleGlassesBack();
            }
            return true;
        }
        if (ninjaWebView != null && fullscreenHolder == null && customView == null && dispatchPageKey(event)) {
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private boolean dispatchPageKey(KeyEvent event) {
        int key = event.getKeyCode();
        // Rokid can precede Enter or a pair of swipe keys with a contact notification.
        if (key == KeyEvent.KEYCODE_NOTIFICATION && fullPage && event.getAction() == KeyEvent.ACTION_DOWN) {
            revealNotificationUntil = glassesMouse.pointerInput() ? event.getEventTime() + 800 : 0;
        }
        if (key == KeyEvent.KEYCODE_MENU) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                cancelPageGesture(event.getEventTime());
                if (isToolbarMouseActive()) toggleGlassesMouse();
                holdBrowserControls();
            }
            return true;
        }
        int direction = GlassesDirectionKeys.direction(event);
        boolean tap = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                || key == KeyEvent.KEYCODE_BUTTON_A || key == KeyEvent.KEYCODE_SPACE;
        if (direction == 0 && !tap) return false;
        if (pageTouchActive || revealTouch || event.getEventTime() - lastPageTouch < 65) return true;
        if (direction != 0) {
            if (directionKeys.take(event)) {
                cancelPageGesture(event.getEventTime());
                if (revealOnKey(event)) return true;
                if (glassesMouse.isActive()) GlassesPageNavigation.scroll(ninjaWebView, direction);
                else moveSelection(direction);
            }
        } else if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            revealTapDown = revealOnKey(event) ? event.getDownTime() : -1;
        } else if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
            if (event.getDownTime() == revealTapDown) return true;
            long time = event.getEventTime();
            if (time - event.getDownTime() >= ViewConfiguration.getLongPressTimeout()) {
                cancelPageGesture(time);
                if (!isToolbarMouseActive()) holdBrowserControls();
            } else {
                handlePageKeyClick(event);
            }
        }
        return true;
    }

    private boolean revealOnKey(KeyEvent event) {
        boolean revealed = glassesMouse.pointerInput() || event.getEventTime() < revealNotificationUntil;
        revealNotificationUntil = 0;
        return revealed;
    }

    private void handlePageKeyClick(KeyEvent event) {
        int timeout = ViewConfiguration.getDoubleTapTimeout();
        long gap = event.getDownTime() - pendingPageKeyUp;
        boolean doubleClick = pendingPageKeyUp >= 0 && event.getKeyCode() == pendingPageKeyCode
                && gap >= 0 && gap <= timeout;
        cancelPendingPageKeyClick();
        if (doubleClick) {
            handlePageDoubleTap();
        } else {
            pendingPageKeyUp = event.getEventTime();
            pendingPageKeyCode = event.getKeyCode();
            screenHandler.postDelayed(confirmPageKeyClick, timeout);
        }
    }

    private void cancelPendingPageKeyClick() {
        pendingPageKeyUp = -1;
        screenHandler.removeCallbacks(confirmPageKeyClick);
    }

    private void cancelPageGesture(long time) {
        cancelPendingPageKeyClick();
        MotionEvent event = MotionEvent.obtain(time, time, MotionEvent.ACTION_CANCEL, pageTouchX, pageTouchY, 0);
        try {
            pageGestures.onTouchEvent(event);
        } finally {
            event.recycle();
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) refreshScreenTimeout();
        if (GlassesPointer.isDirectPointer(event)) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN && fullPage) glassesMouse.pointerInput();
            return super.dispatchTouchEvent(event);
        }
        boolean touchpad = rokidTouchpad || event.isFromSource(InputDevice.SOURCE_TOUCHPAD);
        if (touchpad && glassesKeyboard != null && glassesKeyboard.dispatchTouchpad(event)) return true;
        if (!touchpad || ninjaWebView == null || glassesKeyboard != null || customView != null) {
            return super.dispatchTouchEvent(event);
        }
        int action = event.getActionMasked();
        boolean mouse = glassesMouse.isActive();
        if (action == MotionEvent.ACTION_DOWN) {
            revealTouch = glassesMouse.pointerInput() || event.getEventTime() < revealNotificationUntil;
            revealNotificationUntil = 0;
        }
        if (revealTouch) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                revealTouch = false;
                lastPageTouch = event.getEventTime();
            }
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            cancelPendingPageKeyClick();
            pageTouchActive = true;
            pageTouchHeld = false;
            pageTouchX = event.getX();
            pageTouchY = event.getY();
            mouseSwipeDirection = 0;
        }
        if (!pageTouchActive) return super.dispatchTouchEvent(event);
        float x = event.getX() - pageTouchX;
        float y = event.getY() - pageTouchY;
        float distance = Math.abs(x) > Math.abs(y) ? x : y;
        int direction = Math.abs(distance) >= glassesPixels(24) ? (distance > 0 ? 1 : -1) : 0;
        if (mouse && mouseSwipeDirection == 0) mouseSwipeDirection = direction;
        if (action == MotionEvent.ACTION_UP && (Math.hypot(x, y) > ViewConfiguration.get(this).getScaledTouchSlop()
                || (isToolbarMouseActive() && event.getEventTime() - event.getDownTime() >= ViewConfiguration.getLongPressTimeout()))) {
            cancelPageGesture(event.getEventTime());
        } else {
            pageGestures.onTouchEvent(event);
        }
        if (action == MotionEvent.ACTION_UP) {
            pageTouchActive = false;
            lastPageTouch = event.getEventTime();
            int swipe = mouse ? mouseSwipeDirection : direction;
            if (!pageTouchHeld && swipe != 0 && directionKeys.takeTouch(swipe, event.getDownTime(), event.getEventTime())) {
                if (mouse) GlassesPageNavigation.scroll(ninjaWebView, swipe);
                else moveSelection(swipe);
            }
        } else if (action == MotionEvent.ACTION_CANCEL) {
            pageTouchActive = false;
        }
        return true;
    }

    private boolean isToolbarMouseActive() {
        return !fullPage && glassesMouse.isActive();
    }

    private void toggleGlassesMouse() {
        if (glassesMouse.isActive()) {
            glassesMouse.stop();
        } else if (!glassesMouse.start()) {
            CatToast.show(this, R.string.rokid_mouse_unavailable);
        }
        pageTouchActive = false;
        selectBrowserTarget(BrowserTarget.MOUSE);
    }

    private void moveSelection(int direction) {
        if (adjustingDisplay) {
            setDisplayOffset(displayOffset + direction * DISPLAY_STEP_DP);
            return;
        }
        if (searchOnSiteLayout.isShown()) {
            ninjaWebView.findNext(direction > 0);
            return;
        }
        switch (browserTarget) {
            case ADDRESS -> selectBrowserTarget(direction > 0 ? BrowserTarget.MICROPHONE : BrowserTarget.SCROLL);
            case MICROPHONE -> selectBrowserTarget(direction < 0 ? BrowserTarget.ADDRESS : BrowserTarget.MENU);
            case MENU -> selectBrowserTarget(direction < 0 ? BrowserTarget.MICROPHONE : BrowserTarget.BACK);
            case BACK -> selectBrowserTarget(direction < 0 ? BrowserTarget.MENU : BrowserTarget.REFRESH);
            case REFRESH -> selectBrowserTarget(direction < 0 ? BrowserTarget.BACK : BrowserTarget.MOUSE);
            case MOUSE -> selectBrowserTarget(direction < 0 ? BrowserTarget.REFRESH : BrowserTarget.FULL_SCREEN_BUTTON);
            case FULL_SCREEN_BUTTON -> selectBrowserTarget(direction < 0 ? BrowserTarget.MOUSE : BrowserTarget.SCROLL);
            case SCROLL, FULL_PAGE -> {
                updateToolbarSelection();
                GlassesPageNavigation.scroll(ninjaWebView, direction);
            }
        }
    }

    private void selectBrowserTarget(BrowserTarget target) {
        browserTarget = target;
        updateToolbarSelection();
    }

    private void tapPage() {
        if (ninjaWebView == null) return;
        if (adjustingDisplay) {
            finishDisplayAdjustment(true);
            return;
        }
        if (searchOnSiteLayout.isShown()) {
            goToPreviousPage();
            return;
        }
        switch (browserTarget) {
            case ADDRESS -> openGlassesAddress();
            case MICROPHONE -> requestVoiceSearch();
            case MENU -> showBrowserMenu();
            case BACK -> goToPreviousPage();
            case REFRESH -> reloadWebview();
            case MOUSE -> toggleGlassesMouse();
            case FULL_SCREEN_BUTTON -> {
                selectBrowserTarget(BrowserTarget.FULL_PAGE);
                if (ninjaWebView.needsReload()) tapPage();
            }
            case SCROLL, FULL_PAGE -> {
                if (ninjaWebView.needsReload()) {
                    ninjaWebView.reload();
                    updateToolbarSelection();
                }
            }
        }
    }

    @Override
    protected void onNewIntent(final Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override
    protected void onStart() {
        super.onStart();
        voiceSearch.warm(WhisperModel.selected(sp));
    }

    @Override
    public void onResume() {
        super.onResume();
        dismissIdleScreen();
        refreshScreenTimeout();
        int savedOffset = sp.getInt("glasses_display_offset", 0);
        if (!adjustingDisplay && savedOffset != displayOffset) setDisplayOffset(savedOffset);
        if (1 == sp.getInt("restart_changed", 0)) {
            triggerRebirth(context);
        }
        final Intent intent = getIntent();
        // A singleTask relaunch may deliver MAIN again between onCreate and onResume.
        if (restoredOnLaunch && intent != null && Intent.ACTION_MAIN.equals(intent.getAction())) {
            intent.setAction("");
        }
        restoredOnLaunch = false;
        if (null != intent && null != intent.getAction() && !intent.getAction().isEmpty()) {
            dispatchIntent(intent);
            intent.setAction("");
            intent.setData(null);
        } else if (currentAlbumController == null) {
            openGoogleHome();
        }
        if (ninjaWebView != null) ninjaWebView.refreshDefaultWebsiteView();
        if (fullPage) glassesMouse.start();
    }

    @Override
    protected void onPause() {
        cancelPageGesture(SystemClock.uptimeMillis());
        revealTouch = false;
        revealNotificationUntil = 0;
        if (fullPage) glassesMouse.stop();
        else if (glassesMouse.isActive()) toggleGlassesMouse();
        super.onPause();
    }

    @Override
    protected void onStop() {
        if (voiceSearch != null) voiceSearch.stop();
        if (voiceSearchDialog != null) voiceSearchDialog.dismiss();
        screenHandler.removeCallbacks(enterDisplayIdle);
        screenHandler.removeCallbacks(releasePlaybackHold);
        dismissIdleScreen();
        setScreenAwake(false);
        if (!isFinishing() && !isChangingConfigurations()) saveOpenedTabs();
        super.onStop();
    }

    private int screenTimeoutSeconds() {
        if (sp.getBoolean("sp_screenOn", false)) return -1;
        // The previous version offered two- and five-minute holds.
        return Math.min(60, sp.getInt(SCREEN_AWAKE_SECONDS, 0));
    }

    private void refreshScreenTimeout() {
        screenHandler.removeCallbacks(enterDisplayIdle);
        int seconds = screenTimeoutSeconds();
        boolean usingVoiceSearch = voiceSearchDialog != null || reviewingVoiceSearch;
        setScreenAwake(usingVoiceSearch || seconds != 0 || screenHandler.hasCallbacks(releasePlaybackHold));
        if (!usingVoiceSearch && seconds > 0) {
            screenHandler.postDelayed(enterDisplayIdle, seconds * 1_000L);
        }
    }

    public void onMediaProgress(NinjaWebView tab, boolean video) {
        if (tab != currentAlbumController || !tab.isForeground() || isFinishing()
                || !getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return;
        // A slow player can start after the idle dialog appears but before Android sleeps.
        dismissIdleScreen();
        if (video && fullPage && customView == null) glassesMouse.videoProgress();
        // Playback counts as activity for the browser's own black screen. With the
        // device timeout, briefly hold the window instead. No persistent wake lock
        // survives a pause, navigation, removed player or renderer failure.
        if (screenTimeoutSeconds() == 0) {
            screenHandler.removeCallbacks(releasePlaybackHold);
            screenHandler.postDelayed(releasePlaybackHold, 2000);
        }
        refreshScreenTimeout();
    }

    private void setScreenAwake(boolean awake) {
        Window window = getWindow();
        int flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        if (((window.getAttributes().flags & flag) != 0) != awake) window.setFlags(awake ? flag : 0, flag);
    }

    private void showIdleScreen() {
        if (isFinishing() || idleScreen != null
                || !getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return;
        // Black leaves the Rokid HUD unlit even when Android's own timeout is longer.
        idleScreen = new Dialog(this, android.R.style.Theme_Material_NoActionBar_Fullscreen) {
            @Override public boolean dispatchKeyEvent(KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_UP) wakeDisplay();
                return true;
            }

            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_UP) wakeDisplay();
                return true;
            }

            @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_SCROLL) wakeDisplay();
                return true;
            }
        };
        idleScreen.setCancelable(false);
        View black = new View(this);
        black.setBackgroundColor(Color.BLACK);
        black.setDefaultFocusHighlightEnabled(false);
        idleScreen.setContentView(black);
        Window window = Objects.requireNonNull(idleScreen.getWindow());
        window.setWindowAnimations(0);
        window.setBackgroundDrawableResource(android.R.color.black);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.getDecorView().setDefaultFocusHighlightEnabled(false);
        idleScreen.show();
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        WindowCompat.getInsetsController(window, window.getDecorView()).hide(WindowInsetsCompat.Type.systemBars());
        setScreenAwake(false);
    }

    private void wakeDisplay() {
        dismissIdleScreen();
        refreshScreenTimeout();
    }

    private void dismissIdleScreen() {
        if (idleScreen != null) {
            idleScreen.dismiss();
            idleScreen = null;
        }
    }

    @Override
    public void onDestroy() {
        screenHandler.removeCallbacks(finishRecovery);
        if (downloadReceiver != null) unregisterReceiver(downloadReceiver);
        if (voiceSearch != null) voiceSearch.close();
        closeGlassesKeyboard();
        Context appContext = getApplicationContext();
        if (isFinishing()) DeleteUtils.checkAndExecuteAutoDelete(appContext);

        if (isFinishing()) sp.edit().putBoolean("wasClosedCleanly", true).remove(RECOVERY_PENDING).apply();

        NotificationManager nm = (NotificationManager) appContext.getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(1);

        contentFrame.removeAllViews();
        BrowserContainer.clear();

        if (isFinishing() && !sp.getBoolean("sp_reloadTabs", false)) {
            sp.edit().remove("openTabs").apply();
        }
        super.onDestroy();
    }


    @Override
    public boolean onKeyDown(final int keyCode, final KeyEvent event) {
        if (KeyEvent.KEYCODE_MENU == keyCode) {
            showBrowserMenu();
        }
        return false;
    }
    @Override
    public synchronized void showAlbum(final AlbumController controller) {
        if (controller == null) return;
        if (controller != currentAlbumController) glassesMouse.endVideo();
        closeGlassesKeyboard();

        // 1. Tab-Status umschalten
        if (currentAlbumController != null) currentAlbumController.deactivate();
        currentAlbumController = controller;
        currentAlbumController.activate();
        if (controller instanceof NinjaWebView web) web.refreshDefaultWebsiteView();

        final View av = (View) controller;
        av.animate().cancel();
        if (av.getBackground() != null) contentFrame.setBackground(av.getBackground());
        detachFromParent(av);

        // Bestehende Fehler-Overlays entfernen & laufende Animationen stoppen
        for (int i = contentFrame.getChildCount() - 1; i >= 0; i--) {
            View child = contentFrame.getChildAt(i);
            child.animate().cancel();
            if (child.getId() == R.id.error_layout_root) contentFrame.removeViewAt(i);
        }

        // 2. Ansicht austauschen (mit Crossfade bei > 1 Tab)
        if (contentFrame.isLaidOut() && contentFrame.getChildCount() > 0 && BrowserContainer.size() > 1) {
            final View oldView = contentFrame.getChildAt(0);
            oldView.animate()
                    .alpha(0f)
                    .setDuration(200)
                    .withEndAction(() -> contentFrame.removeView(oldView))
                    .start();

            av.setAlpha(0f);
            contentFrame.addView(av);
            av.animate().alpha(1f).setDuration(200).start();
        } else {
            contentFrame.removeAllViews();
            av.setAlpha(1f);
            contentFrame.addView(av);
        }

        // 3. Prüfen, ob der neue Tab selbst einen Fehler hat
        if (av instanceof NinjaWebView webView
                && webView.getWebViewClient() instanceof NinjaWebViewClient client
                && client.hasError()
                && client.getErrorLayout() != null) {

            av.setVisibility(View.INVISIBLE);
            View errView = client.getErrorLayout();
            detachFromParent(errView);
            contentFrame.addView(errView);
            errView.setVisibility(View.VISIBLE);
        } else {
            av.setVisibility(View.VISIBLE);
        }

        // 4. Adresszeile aktualisieren
        if (controller instanceof NinjaWebView web && web.needsReload()) {
            ninjaWebView = web;
            selectBrowserTarget(BrowserTarget.SCROLL);
        }
        try {
            updateOmniBox();
        } catch (final Exception ignored) {}
    }

    private void detachFromParent(View view) {
        if (view != null && view.getParent() instanceof ViewGroup parent) {
            parent.removeView(view);
        }
    }
    @Override
    public synchronized void removeAlbum(AlbumController controller) {
        if (controller == null) return;

        // Fall A: Nur noch ein Tab offen
        if (BrowserContainer.size() <= 1) {
            if (sp.getBoolean("sp_reopenLastTab", false)) {
                String defaultUrl = "https://codeberg.org";
                String favoriteUrl = Objects.requireNonNullElse(sp.getString("favoriteURL", defaultUrl), defaultUrl);
                ninjaWebView.loadUrl(favoriteUrl);
                saveOpenedTabs();
            } else {
                exitBrowser();
            }
            return;
        }

        // Fall B: Mehrere Tabs offen -> Bestätigung abwarten
        closeTabConfirmation(() -> {
            AlbumController predecessor = currentAlbumController;
            if (controller == currentAlbumController && controller instanceof NinjaWebView webView) {
                predecessor = webView.getPredecessor();
            }

            int index = BrowserContainer.indexOf(controller);
            if (controller == currentAlbumController) {
                selectBrowserTarget(BrowserTarget.SCROLL);
                detachFromParent((View) controller);
                currentAlbumController = null;
            }
            BrowserContainer.remove(controller);

            if (index != -1 && adapterTabRecycling != null) {
                adapterTabRecycling.notifyItemRemoved(index);
            }

            AlbumController nextTab;
            if (predecessor != null && BrowserContainer.list().contains(predecessor)) {
                nextTab = predecessor;
            } else {
                int fallbackIndex = Math.min(Math.max(0, index), BrowserContainer.size() - 1);
                nextTab = BrowserContainer.get(fallbackIndex);
            }

            showAlbum(nextTab);
            saveOpenedTabs();
        });
    }

    @Override
    public synchronized void updateProgress(final int progress) {
        if (progressBar == null || !(currentAlbumController instanceof NinjaWebView activeWebView) || !activeWebView.isForeground()) {
            return;
        }
        if (progress < 100) {
            if (progressBar.getVisibility() != VISIBLE) {
                progressBar.setVisibility(VISIBLE);
            }
            progressBar.setProgressCompat(progress, true);
        } else {
            progressBar.setVisibility(GONE);
            updateOmniBox();
        }
    }

    @Override
    public void showFileChooser(final ValueCallback<Uri[]> filePathCallback) {
        if (null != mFilePathCallback) {
            mFilePathCallback.onReceiveValue(null);
        }
        mFilePathCallback = filePathCallback;
        checkPermissionAndProceed();
    }
    private void checkPermissionAndProceed() {
        if (PermissionUtils.hasPermission(this, PermissionUtils.PermissionType.CAMERA)) {
            startCustomFileChooser(true);
        } else {
            final String cameraPermission = PermissionUtils.getManifestString(PermissionUtils.PermissionType.CAMERA);
            requestCameraPermissionLauncher.launch(cameraPermission);
        }
    }
    private void startCustomFileChooser(final boolean includeCamera) {
        final Intent pickIntent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pickIntent.addCategory(Intent.CATEGORY_OPENABLE);
        pickIntent.setType("*/*");

        final String[] mimeTypes = {"image/*", "video/*", "*/*"};
        pickIntent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        pickIntent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);

        final Intent chooserIntent;
        if (includeCamera) {
            final Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            setupCameraUri();
            if (null != cameraPhotoUri) {
                takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, cameraPhotoUri);
                chooserIntent = Intent.createChooser(pickIntent, null);
                chooserIntent.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{takePictureIntent});
            } else {
                chooserIntent = Intent.createChooser(pickIntent, null);
            }
        } else {
            CatToast.show(context, getString(R.string.app_error), 2);
            chooserIntent = Intent.createChooser(pickIntent, null);
        }
        fileChooserLauncher.launch(chooserIntent);
    }
    private void setupCameraUri() {
        try {
            currentPhotoFile = createImageFile();
            cameraPhotoUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", currentPhotoFile);
        } catch (final IOException e) {
            Log.e("Upload", "Fehler beim Erstellen der Kamera-Datei", e);
            currentPhotoFile = null;
            cameraPhotoUri = null;
        }
    }
    private File createImageFile() throws IOException {
        final String imageFileName = "JPEG_" + System.currentTimeMillis() + "_";
        final File storageDir = getCacheDir();
        return File.createTempFile(imageFileName, ".jpg", storageDir);
    }

    private WebChromeClient.CustomViewCallback customViewCallback;

    @Override
    public void onShowCustomView(final View view, final WebChromeClient.CustomViewCallback callback) {
        if (view == null) return;
        if (customView != null) {
            if (callback != null) callback.onCustomViewHidden();
            return;
        }

        customView = view;
        customViewCallback = callback;

        final FrameLayout.LayoutParams matchParent = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        );

        fullscreenHolder = new FrameLayout(context);
        fullscreenHolder.addView(customView, matchParent);

        if (getWindow().getDecorView() instanceof FrameLayout decorView) {
            decorView.addView(fullscreenHolder, matchParent);
        }

        if (currentAlbumController instanceof View albumView) {
            albumView.setVisibility(GONE);
        }
        setCustomFullscreen(true);
    }

    @Override
    public void onHideCustomView() {
        if (customView == null) return;

        if (getWindow().getDecorView() instanceof FrameLayout decorView && fullscreenHolder != null) {
            decorView.removeView(fullscreenHolder);
        }

        fullscreenHolder = null;
        customView = null;

        if (customViewCallback != null) {
            customViewCallback.onCustomViewHidden();
            customViewCallback = null;
        }

        if (currentAlbumController instanceof View albumView) {
            albumView.setVisibility(VISIBLE);
        }
        setCustomFullscreen(false);
        contentFrame.requestFocus();
    }

    @SuppressLint("ClickableViewAccessibility")
    private void initOverview() {
        recyclerViewTabs = dialogOverview.findViewById(R.id.recyclerViewTabs);

        final View scrollDividerBottom = dialogOverview.findViewById(R.id.scrollDividerBottom);
        final View scrollDividerTop = dialogOverview.findViewById(R.id.scrollDividerTop);
        assert null != scrollDividerBottom;
        assert null != scrollDividerTop;

        // 1. Tab-Adapter sicherstellen, falls er noch null ist
        if (adapterTabRecycling == null) {
            adapterTabRecycling = new AdapterTabs(context, this);
        }
        for (AlbumController album : BrowserContainer.list()) {
            if (album instanceof NinjaWebView) {
                ((NinjaWebView) album).setAdapterTabRecycling(adapterTabRecycling);
            }
        }
        adapterTabRecycling.setActiveAlbum(currentAlbumController);

        // 2. RecyclerView einmalig sauber konfigurieren
        if (recyclerViewTabs != null) {
            LinearLayoutManager layoutManager = new LinearLayoutManager(context);
            layoutManager.setStackFromEnd(true); // <-- Sorgt dafür, dass auch bei 2 Tabs unten befüllt wird!
            recyclerViewTabs.setLayoutManager(layoutManager);

            if (recyclerViewTabs.getItemAnimator() instanceof SimpleItemAnimator) {
                ((SimpleItemAnimator) recyclerViewTabs.getItemAnimator()).setSupportsChangeAnimations(false);
            }
            recyclerViewTabs.setAdapter(adapterTabRecycling);
            if (adapterTabRecycling.getItemCount() > 0) {
                recyclerViewTabs.scrollToPosition(adapterTabRecycling.getItemCount() - 1);
            }
            HelperUtils.setupDialogDividers(recyclerViewTabs, scrollDividerTop, scrollDividerBottom);
            HelperUtils.attachFastScroller(recyclerViewTabs);
        }

        final AtomicInteger intPage = new AtomicInteger();
        var pageZeroBadge = bottom_navigation.getOrCreateBadge(R.id.page_0);

        float density = context.getResources().getDisplayMetrics().density;
        pageZeroBadge.setHorizontalOffset(Math.round(0 * density));
        pageZeroBadge.setVerticalOffset(Math.round(5 * density));
        pageZeroBadge.setBackgroundColor(HelperUtils.AppColors.colorSecondary);
        pageZeroBadge.setBadgeTextColor(HelperUtils.AppColors.colorOnSecondary);
        if (BrowserContainer.size() > 1) {
            pageZeroBadge.setNumber(BrowserContainer.size());
        }

        // 3. Navigation-Listener für die Übersicht festlegen
        bottom_navigation.setOnItemSelectedListener(menuItem -> {
            final int itemId = menuItem.getItemId();
            // REITER A: Offene Tabs (Page 0)
            if (itemId == R.id.page_0) {
                fab_overview.setImageResource(R.drawable.icon_tab);
                overViewTab = getString(R.string.album_title_tab);
                intPage.set(R.id.page_0);
                recyclerViewTabs.setAdapter(adapterTabRecycling);
                if (adapterTabRecycling.getItemCount() > 0) {
                    recyclerViewTabs.scrollToPosition(adapterTabRecycling.getItemCount() - 1);
                }
            }
            // REITER B: Lesezeichen (Page 2)
            else if (itemId == R.id.page_2) {
                final RecordAction action = new RecordAction(context);
                try {
                    action.open(true);
                    final boolean isBookmarked = ninjaWebView != null && action.checkUrl(ninjaWebView.getUrl(), RecordUnit.TABLE_BOOKMARK);
                    fab_overview.setImageResource(isBookmarked ? R.drawable.icon_bookmark_added : R.drawable.icon_bookmark);
                } catch (final Exception e) {
                    Log.e(TAG, "Bookmark action error: " + e);
                } finally {
                    action.close();
                }
                overViewTab = getString(R.string.album_title_bookmarks);
                intPage.set(R.id.page_2);

                action.open(false);
                final List<Record> bookmarkList = action.listBookmark(activity, filter, filterBy);
                action.close();

                adapter = new AdapterRecord(context, bookmarkList, new AdapterRecord.OnRecordClickListener() {
                    @Override
                    public void onItemClick(Record record, int position) {
                        ninjaWebView.loadUrl(record.getUrl());
                        hideOverview();
                    }

                    @Override
                    public void onItemLongClick(View anchorView, Record record, int position) {
                        showOverflow(dialogOverview, 3, record.getTitle(), record.getUrl(), adapter, bookmarkList, position);
                    }
                });

                recyclerViewTabs.setAdapter(adapter);
                if (adapter.getItemCount() > 0) {
                    recyclerViewTabs.scrollToPosition(adapter.getItemCount() - 1);
                }
                filter = false;
            }

            // REITER C: Verlauf / Chronik (Page 3)
            else if (itemId == R.id.page_3) {
                fab_overview.setImageResource(R.drawable.icon_history);
                overViewTab = getString(R.string.album_title_history);
                intPage.set(R.id.page_3);

                final RecordAction action = new RecordAction(context);
                action.open(false);
                final List<Record> historyList = action.listHistory(context);
                action.close();

                adapter = new AdapterRecord(context, historyList, new AdapterRecord.OnRecordClickListener() {
                    @Override
                    public void onItemClick(Record record, int position) {
                        ninjaWebView.loadUrl(BrowserUnit.restoreYouTubeHistoryUrl(record.getUrl()));
                        hideOverview();
                    }

                    @Override
                    public void onItemLongClick(View anchorView, Record record, int position) {
                        showOverflow(dialogOverview, 4, record.getTitle(), record.getUrl(), adapter, historyList, position);
                    }
                });

                recyclerViewTabs.setAdapter(adapter);
                if (adapter.getItemCount() > 0) {
                    recyclerViewTabs.scrollToPosition(adapter.getItemCount() - 1);
                }
            }

            // REITER D: Optionen-Menü (Page 4)
            else if (itemId == R.id.page_4) {
                final PopupMenu popup = new PopupMenu(this, bottom_navigation.findViewById(R.id.page_2));
                popup.setForceShowIcon(true);
                popup.setOnDismissListener(menu -> setSelectedTab());

                final int currentSelected = bottom_navigation.getSelectedItemId();
                if (currentSelected == R.id.page_0) popup.inflate(R.menu.menu_help);
                else if (currentSelected == R.id.page_2) popup.inflate(R.menu.menu_list_bookmark);
                else if (currentSelected == R.id.page_3) popup.inflate(R.menu.menu_list_history);

                popup.setOnMenuItemClickListener(item -> {
                    final int id = item.getItemId();

                    if (id == R.id.menu_delete) {
                        final Snackbar snackbarBottom = Snackbar.make(bottom_navigation, R.string.hint_database, Snackbar.LENGTH_SHORT);
                        HelperUtils.makeSnackbarRound(snackbarBottom);
                        snackbarBottom.setAction(context.getString(R.string.app_ok), v -> {
                            if (overViewTab.equals(getString(R.string.album_title_bookmarks))) {
                                BrowserUnit.clearBookmark(context);
                                bottom_navigation.setSelectedItemId(R.id.page_2);
                            } else if (overViewTab.equals(getString(R.string.album_title_history))) {
                                BrowserUnit.clearHistory(context);
                                bottom_navigation.setSelectedItemId(R.id.page_3);
                            }
                        });
                        snackbarBottom.show();
                    } else if (id == R.id.menu_sortName) {
                        sp.edit().putString("sort_bookmark", "title").putBoolean("sort_bookmarkDomain", false).apply();
                        bottom_navigation.setSelectedItemId(R.id.page_2);
                    } else if (id == R.id.menu_sortIcon) {
                        sp.edit().putString("sort_bookmark", "time").putBoolean("sort_bookmarkDomain", false).apply();
                        bottom_navigation.setSelectedItemId(R.id.page_2);
                    } else if (id == R.id.menu_sortDate) {
                        sp.edit().putBoolean("sort_historyDomain", false).apply();
                        bottom_navigation.setSelectedItemId(R.id.page_3);
                    } else if (id == R.id.menu_sortDomain) {
                        if (overViewTab.equals(getString(R.string.album_title_bookmarks))) {
                            sp.edit().putBoolean("sort_bookmarkDomain", true).apply();
                            bottom_navigation.setSelectedItemId(R.id.page_2);
                        } else if (overViewTab.equals(getString(R.string.album_title_history))) {
                            sp.edit().putBoolean("sort_historyDomain", true).apply();
                            bottom_navigation.setSelectedItemId(R.id.page_3);
                        }
                    } else if (id == R.id.menu_filter) {
                        showDialogFilter();
                    } else if (id == R.id.menu_help) {
                        final Uri webpage = Uri.parse("https://codeberg.org/Gaukler_Faun/FOSS_Browser/wiki/Overview");
                        BrowserUnit.intentURL(this, webpage);
                    }
                    return true;
                });
                popup.show();
            }
            return true;
        });
        // 4. Long-Click-Geste für das Lesezeichen-Icon konfigurieren
        final View pageTwoView = bottom_navigation.findViewById(R.id.page_2);
        if (null != pageTwoView) {
            pageTwoView.setOnLongClickListener(v -> {
                showDialogFilter();
                return true;
            });
        }
        setSelectedTab();
    }

    // ==========================================
    // OMNIBOX INITIALISIERUNG (TEIL 1 & 2)
    // ==========================================
    @SuppressLint({"ClickableViewAccessibility", "UnsafeOptInUsageError"})
    private void initOmniBox() {
        appBar = findViewById(R.id.appBar);
        appBar_title = findViewById(R.id.appBar_title);
        contentView = findViewById(android.R.id.content);
        appBar_buttons = findViewById(R.id.appBar_buttons);
        bindToolbarButton(R.id.appBar, BrowserTarget.ADDRESS);
        bindToolbarButton(R.id.rokid_omnibox_mic, BrowserTarget.MICROPHONE);
        bindToolbarButton(R.id.rokid_omnibox_menu, BrowserTarget.MENU);
        bindToolbarButton(R.id.rokid_omnibox_back, BrowserTarget.BACK);
        bindToolbarButton(R.id.rokid_omnibox_refresh, BrowserTarget.REFRESH);
        bindToolbarButton(R.id.rokid_omnibox_mouse, BrowserTarget.MOUSE);
        bindToolbarButton(R.id.rokid_omnibox_full_screen, BrowserTarget.FULL_SCREEN_BUTTON);
        updateToolbarSelection();
        appBar.setOnLongClickListener(v -> {
            showBrowserMenu();
            return true;
        });

        fab_menu = findViewById(R.id.fab_menu);
        fab_menu.setOnClickListener(view -> showBrowserMenu());
        fab_menu.setOnLongClickListener(view -> {
            performGesture("setting_gesture_tabButton", ninjaWebView.getUrl());
            return true;
        });

        fab_overview = findViewById(R.id.fab_overview);
        fab_overview.setOnClickListener(v -> showOverview());
        fab_overview.setOnLongClickListener(v -> {
            performGesture("setting_gesture_overViewButton", ninjaWebView.getUrl());
            return true;
        });

        list_search = dialogViewSearch.findViewById(R.id.list_search);
        HelperUtils.setupRecylerView(context,dialogViewSearch,adapterSearch);
        HelperUtils.attachFastScroller(list_search);

        progressBar = findViewById(R.id.menu_progress_bar);
        badgeDrawable = BadgeDrawable.create(context);badgeDrawable.setHorizontalOffsetWithText(56);
        badgeDrawable.setVerticalOffset(56);
        badgeDrawable.setBackgroundColor(HelperUtils.AppColors.colorSecondary);
        badgeDrawable.setBadgeTextColor(HelperUtils.AppColors.colorOnSecondary);

        fab_overview.setOnTouchListener(new SwipeTouchListener(context) {
            public void onSwipeTop() {performGesture("setting_gesture_tb_up", ninjaWebView.getUrl());}
            public void onSwipeBottom() {performGesture("setting_gesture_tb_down", ninjaWebView.getUrl());}
            public void onSwipeRight() {performGesture("setting_gesture_tb_right", ninjaWebView.getUrl());}
            public void onSwipeLeft() {performGesture("setting_gesture_tb_left", ninjaWebView.getUrl());}
        });

        fab_menu.setOnTouchListener(new SwipeTouchListener(context) {
            public void onSwipeTop() {performGesture("setting_gesture_nav_up", ninjaWebView.getUrl());}
            public void onSwipeBottom() {performGesture("setting_gesture_nav_down", ninjaWebView.getUrl());}
            public void onSwipeRight() {performGesture("setting_gesture_nav_right", ninjaWebView.getUrl());}
            public void onSwipeLeft() {performGesture("setting_gesture_nav_left", ninjaWebView.getUrl());}
        });

        TextInputLayout search_textField = dialogViewSearch.findViewById(R.id.search_textField);
        search_input = dialogViewSearch.findViewById(R.id.search_input);
        dialogViewSearch.findViewById(R.id.search_voice_button).setOnClickListener(view -> requestVoiceSearch());

        search_textField.setStartIconOnClickListener(v -> {
            if (TextUtils.isEmpty(search_input.getText())) hideSearch();
            else search_input.setText("");
        });

        search_textField.setEndIconOnClickListener(v ->
                handleFinalSearch(Objects.toString(search_input.getText(), "").trim()));

        search_textField.setEndIconOnLongClickListener(v -> {
            String query = Objects.toString(search_input.getText(), "").trim();
            if (!query.isEmpty() && !query.equals(ninjaWebView.getUrl())) {
                showDialogCustomSearches(query);
                dialogSearch.cancel();
            } else {
                CatToast.show(this, R.string.toast_input_empty, 3);
            }
            return true;
        });

        search_input = dialogViewSearch.findViewById(R.id.search_input);
        search_input.setOnEditorActionListener((v, actionId, event) -> {
            handleFinalSearch(Objects.requireNonNull(search_input.getText()).toString().trim());
            return true;
        });

        final ColorStateList colorActive = ColorStateList.valueOf(HelperUtils.AppColors.colorOnSurface);
        final ColorStateList colorInactive = ColorStateList.valueOf(Color.GRAY);

        search_input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(final CharSequence s, final int start, final int count, final int after) {}

            @Override
            public void onTextChanged(final CharSequence s, final int start, final int before, final int count) {
                if (null == s) return;
                final ColorStateList tint = (!TextUtils.isEmpty(s)) ? colorActive : colorInactive;
                search_textField.setStartIconTintList(tint);
                search_textField.setEndIconTintList(tint);
                adapterSearch.getFilter().filter(s);
            }

            @Override
            public void afterTextChanged(final Editable s) {}
        });
    }

    // ==========================================
    // FINALE SUCHABFRAGE AUSFÜHREN
    // ==========================================
    private void handleFinalSearch(final String query) {
        String term = query.trim();
        if (term.isEmpty()) {
            CatToast.show(this, R.string.toast_input_empty, 3);
            return;
        }
        search_input.setText(term);
        ((TextView) findViewById(R.id.appbar_URL)).setText(term);
        hideSearch();
        selectBrowserTarget(browserTarget == BrowserTarget.FULL_PAGE ? BrowserTarget.FULL_PAGE : BrowserTarget.SCROLL);
        String url = BrowserUnit.queryWrapper(this, term);
        ninjaWebView.loadUrl(url);
    }

    private void openGlassesAddress() {
        refreshScreenTimeout();
        if (!fullPage) selectBrowserTarget(BrowserTarget.ADDRESS);
        initSearch();
        String url = ninjaWebView.getUrl();
        String query = googleQueryFromUrl(url);
        search_input.setText(!query.isEmpty() || isGoogleHome(url) || "about:blank".equals(url) ? query : url);
        search_input.setShowSoftInputOnFocus(false);
        dialogSearch.show();
        final Window searchWindow = Objects.requireNonNull(dialogSearch.getWindow());
        final View hud = findViewById(R.id.main);
        final WindowManager.LayoutParams params = searchWindow.getAttributes();
        params.y = hudBottomPadding();
        params.height = hud.getHeight() - hud.getPaddingTop() - hud.getPaddingBottom();
        searchWindow.setAttributes(params);
        WindowCompat.getInsetsController(searchWindow, searchWindow.getDecorView())
                .hide(WindowInsetsCompat.Type.systemBars());
        search_input.requestFocus();
        search_input.selectAll();
        restoreAddressKeyboard();
    }

    private void restoreAddressKeyboard() {
        if (isFinishing() || dialogSearch == null || !dialogSearch.isShowing()) return;
        search_input.post(() -> {
            if (voiceSearchDialog != null || !dialogSearch.isShowing()) return;
            search_input.requestFocus();
            openNativeGlassesEditor(search_input, () -> handleFinalSearch(search_input.getText().toString().trim()));
        });
    }

    private void requestVoiceSearch() {
        requestVoiceInput(null);
    }

    private void requestVoiceInput(GlassesKeyboard editor) {
        if (isFinishing() || ninjaWebView == null || voiceSearchDialog != null || onVoicePermissionResult != null) return;
        if (editor == null) closeGlassesKeyboard();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onVoicePermissionResult = granted -> {
                if (granted) listenForVoiceInput(editor);
                else {
                    CatToast.show(this, R.string.rokid_voice_permission, 3);
                    if (editor == null) restoreAddressKeyboard();
                }
            };
            requestVoicePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        } else {
            listenForVoiceInput(editor);
        }
    }

    private void listenForVoiceInput(GlassesKeyboard editor) {
        if (isFinishing() || ninjaWebView == null || voiceSearchDialog != null
                || (editor != null && glassesKeyboard != editor)
                || !getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) return;
        int seconds = sp.getInt(VOICE_TIMEOUT_SECONDS, 10);
        WhisperModel.Variant model = WhisperModel.selected(sp);
        dictationKeyboard = editor;
        VoiceDialog ui = new VoiceDialog(editor == null ? R.string.rokid_voice_search : R.string.rokid_voice_dictation,
                R.string.rokid_voice_preparing, () -> {
                    if (editor == null) restoreAddressKeyboard();
                });
        AlertDialog dialog = ui.dialog;
        OfflineVoiceSearch.Listener listener = new OfflineVoiceSearch.Listener() {
            @Override public void onModelProgress(long bytes, long total) {
                ui.onModelProgress(bytes, total);
            }

            @Override public void onModelError() {
                ui.onModelError();
            }

            @Override public void onListening(boolean usingSavedModel) {
                ui.download.setVisibility(GONE);
                dialog.setMessage(getString(usingSavedModel ? R.string.rokid_voice_listening_saved_model
                        : R.string.rokid_voice_listening, seconds));
            }

            @Override public void onTranscribing() {
                dialog.setMessage(getString(R.string.rokid_voice_processing));
            }

            @Override public void onResult(String transcript) {
                if (transcript.isEmpty()) {
                    CatToast.show(BrowserActivity.this, R.string.rokid_voice_no_speech, 3);
                } else if (editor != null) {
                    if (glassesKeyboard == editor) editor.insertDictation(transcript);
                } else {
                    reviewingVoiceSearch = true;
                }
                dialog.dismiss();
                if (transcript.isEmpty() || editor != null) return;
                if (!dialogSearch.isShowing()) openGlassesAddress();
                search_input.setText(transcript);
                search_input.setSelection(search_input.length());
            }

            @Override public void onError() {
                CatToast.show(BrowserActivity.this, R.string.rokid_voice_error, 3);
                dialog.dismiss();
            }
        };
        ui.start(model, () -> voiceSearch.start(model, seconds, listener));
    }

    /** Shared progress, retry and cancellation for dictation and the model menu. */
    private final class VoiceDialog implements OfflineVoiceSearch.DownloadListener {
        final View download = getLayoutInflater().inflate(R.layout.dialog_voice_download, null);
        final android.widget.ProgressBar progress = download.findViewById(R.id.rokid_model_download_bar);
        final AlertDialog dialog;
        final Button retry;
        final int preparing;
        WhisperModel.Variant model;

        VoiceDialog(int title, int preparing, Runnable onReturn) {
            this.preparing = preparing;
            dialog = new MaterialAlertDialogBuilder(BrowserActivity.this, R.style.RokidDialog)
                    .setTitle(title).setMessage(preparing).setView(download)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.rokid_model_retry, null).create();
            voiceSearchDialog = dialog;
            refreshScreenTimeout();
            dialog.setOnDismissListener(ignored -> {
                if (voiceSearchDialog != dialog) return;
                voiceSearchDialog = null;
                dictationKeyboard = null;
                voiceSearch.cancel();
                if (!isFinishing() && getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                    refreshScreenTimeout();
                    onReturn.run();
                }
            });
            dialog.show();
            Window window = Objects.requireNonNull(dialog.getWindow());
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            window.setBackgroundDrawableResource(android.R.color.black);
            shiftCenteredWindow(window);
            WindowCompat.getInsetsController(window, window.getDecorView()).hide(WindowInsetsCompat.Type.systemBars());
            retry = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        }

        void start(WhisperModel.Variant model, Runnable task) {
            this.model = model;
            retry.setVisibility(GONE);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
            dialog.setMessage(getString(preparing));
            retry.setOnClickListener(view -> start(model, task));
            task.run();
        }

        @Override public void onModelProgress(long bytes, long total) {
            int percent = (int) (bytes * 100 / total);
            download.setVisibility(VISIBLE);
            progress.setProgress(percent);
            dialog.setMessage(bytes == total ? getString(R.string.rokid_model_verifying)
                    : getString(R.string.rokid_model_downloading, getString(model.modelName), percent,
                            bytes / 1_000_000, (total + 500_000) / 1_000_000));
        }

        @Override public void onModelError() {
            download.setVisibility(GONE);
            dialog.setMessage(getString(R.string.rokid_model_download_error));
            retry.setVisibility(VISIBLE);
            retry.requestFocus();
        }
    }

    private void openNativeGlassesEditor(EditText editor, Runnable submit) {
        if (!editor.isAttachedToWindow() || !editor.hasFocus()) return;
        EditorInfo info = new EditorInfo();
        InputConnection connection = editor.onCreateInputConnection(info);
        if (connection != null) showGlassesKeyboard(editor, connection, info, submit);
    }

    public void useGlassesDialogKeyboard(AlertDialog dialog, EditText... fields) {
        if (sp.getBoolean(KeyboardLanguage.FULL, false)) {
            Objects.requireNonNull(dialog.getWindow()).setGravity(Gravity.TOP);
        }
        dialog.setOnKeyListener((window, code, event) -> glassesKeyboard != null && glassesKeyboard.dispatch(event));
        dialog.setOnDismissListener(window -> closeGlassesKeyboard());
        for (int i = 0; i < fields.length; i++) {
            EditText field = fields[i];
            EditText next = i + 1 < fields.length ? fields[i + 1] : null;
            Runnable open = () -> openNativeGlassesEditor(field, () -> {
                if (next != null) next.requestFocus();
                else dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            });
            field.setShowSoftInputOnFocus(false);
            field.setOnClickListener(view -> open.run());
            field.setOnFocusChangeListener((view, focused) -> {
                if (focused) field.post(open);
            });
        }
        fields[0].requestFocus();
        // The first field can already have focus from AlertDialog.show().
        fields[0].performClick();
    }

    public boolean showGlassesKeyboard(View editor, InputConnection connection, EditorInfo info, Runnable submit) {
        if (isFinishing() || !editor.isShown() || !editor.hasFocus()) return false;
        if (glassesKeyboard != null) return true;
        final boolean pageEditor = editor instanceof NinjaWebView;
        Runnable voice = null;
        if (editor == search_input) voice = this::requestVoiceSearch;
        else if (pageEditor && GlassesKeyboard.acceptsDictation(info)) voice = () -> requestVoiceInput(glassesKeyboard);
        glassesKeyboard = new GlassesKeyboard(editor, connection, info,
                () -> editor.isShown() && editor.hasFocus()
                        && (!pageEditor || (ninjaWebView == editor && editor.onCheckIsTextEditor())),
                submit, voice, () -> {
                    boolean cancelDictation = dictationKeyboard != null && dictationKeyboard == glassesKeyboard;
                    if (glassesKeyboard != null && glassesKeyboard.fullHeight() > 0) insetKeyboardEditor(editor, 0);
                    glassesKeyboard = null;
                    glassesMouse.setPaused(false);
                    if (cancelDictation && voiceSearchDialog != null) voiceSearchDialog.dismiss();
                },
                this::refreshScreenTimeout);
        glassesMouse.setPaused(true);
        int height = glassesKeyboard.fullHeight();
        if (height > 0) {
            insetKeyboardEditor(editor, height);
            glassesKeyboard.show(hudBottomPadding());
        } else {
            int padding = editor.getRootView() == getWindow().getDecorView() ? hudBottomPadding() : 0;
            glassesKeyboard.show(padding + glassesPixels(pageEditor ? 0 : 84));
        }
        return true;
    }

    /** Reserve space for the full grid without moving focus or copying typed text. */
    private void insetKeyboardEditor(View editor, int height) {
        if (editor == search_input) {
            dialogViewSearch.setPadding(0, 0, 0, height);
        } else if (editor == searchOnSiteInput) {
            RelativeLayout.LayoutParams params = (RelativeLayout.LayoutParams) searchOnSiteLayout.getLayoutParams();
            params.bottomMargin = height;
            searchOnSiteLayout.setLayoutParams(params);
        } else if (editor instanceof NinjaWebView web) {
            RelativeLayout.LayoutParams params = (RelativeLayout.LayoutParams) contentFrame.getLayoutParams();
            int toolbar = fullPage ? 0 : getResources().getDimensionPixelSize(R.dimen.browser_bar_height);
            params.bottomMargin = Math.max(toolbar, height);
            contentFrame.setLayoutParams(params);
            if (height > 0) {
                GlassesKeyboard current = glassesKeyboard;
                web.postOnAnimation(() -> {
                    if (current == glassesKeyboard && web.hasFocus()) {
                        web.evaluateJavascript("requestAnimationFrame(() => document.activeElement?.scrollIntoView("
                                + "{block:'nearest',inline:'nearest',behavior:'instant'}))", null);
                    }
                });
            }
        } else {
            // A tall dialog (e.g. Save As) can have several fields. Reveal only the active one.
            View content = editor.getRootView().findViewById(android.R.id.content);
            if (content == null) return;
            if (height == 0) {
                content.setTranslationY(0);
                return;
            }
            editor.post(() -> {
                if (glassesKeyboard == null || !glassesKeyboard.edits(editor)) return;
                int[] position = new int[2];
                editor.getLocationOnScreen(position);
                int gridTop = findViewById(R.id.main).getHeight() - hudBottomPadding() - height;
                content.setTranslationY(Math.min(0, gridTop - position[1] - editor.getHeight() - glassesPixels(8)));
            });
        }
    }

    public void closeGlassesKeyboard() {
        if (glassesKeyboard != null) glassesKeyboard.dismiss();
    }

    public void invalidateWebKeyboard(NinjaWebView editor) {
        if (glassesKeyboard != null && glassesKeyboard.edits(editor)) closeGlassesKeyboard();
    }

    public void pageStarted() {
        glassesMouse.endVideo();
        closeGlassesKeyboard();
    }

    public void pageVisible(NinjaWebView page) {
        if (page == currentAlbumController && sp.getBoolean(RECOVERY_PENDING, false)
                && !screenHandler.hasCallbacks(finishRecovery)) {
            screenHandler.postDelayed(finishRecovery, RECOVERY_STABLE_MS);
        }
    }

    private void holdBrowserControls() {
        if (searchOnSiteLayout.isShown()) goToPreviousPage();
        else if (adjustingDisplay) setDisplayOffset(0);
        else showBrowserMenu();
    }

    private void showBrowserMenu() {
        if (ninjaWebView == null || (dialog_overflow != null && dialog_overflow.isShowing())) return;
        String url = ninjaWebView.getAlbumUrl();
        showOverflow(null, 0, ninjaWebView.getTitle(), url, null, null, 0);
    }

    private static boolean websiteAddress(String url) {
        if (TextUtils.isEmpty(url)) return false;
        Uri uri = Uri.parse(url);
        return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                && !TextUtils.isEmpty(uri.getHost());
    }

    private String savedFavorite() {
        String address = sp.getString("favoriteURL", "");
        return websiteAddress(address) ? address : "";
    }

    private void openFavorite() {
        String address = savedFavorite();
        if (address.isEmpty()) {
            CatToast.show(this, R.string.rokid_favorite_hint);
            return;
        }
        selectBrowserTarget(BrowserTarget.SCROLL);
        if (address.equals(ninjaWebView.getUrl())) {
            CatToast.show(this, getString(R.string.rokid_favorite_reloading, HelperUtils.domain(address)));
            ninjaWebView.scrollTo(0, 0);
            ninjaWebView.reload();
        } else {
            ninjaWebView.loadUrl(address);
        }
    }

    private void addPageActions(List<MenuItemOverflow> items) {
        List<MenuItemOverflow> actions = new ArrayList<>();
        MenuItemOverflow openFavorite = null;
        MenuItemOverflow saveFavorite = null;
        MenuItemOverflow saveBookmark = null;
        List<MenuItemOverflow> page = new ArrayList<>();
        List<MenuItemOverflow> sharing = new ArrayList<>();
        List<MenuItemOverflow> browser = new ArrayList<>();
        // Keep optional actions hidden when disabled, and preserve order within groups.
        for (MenuItemOverflow item : items) {
            switch (item.getTitle()) {
                case "menu_openFav" -> openFavorite = item;
                case "menu_fav" -> saveFavorite = item;
                case "menu_save_bookmark" -> saveBookmark = item;
                case "main_menu_new_tabOpen", "main_menu_new_tab", "menu_closeTab",
                        "menu_other_searchSite", "menu_reload" -> page.add(item);
                case "setting_label", "menu_restart", "menu_quit", "app_help" -> browser.add(item);
                default -> sharing.add(item);
            }
        }
        if (openFavorite != null) {
            String favorite = savedFavorite();
            actions.add(openFavorite.withValue(favorite.isEmpty() ? getString(R.string.rokid_favorite_missing)
                    : HelperUtils.domain(favorite)));
        }
        if (saveFavorite != null) actions.add(saveFavorite);
        actions.add(new MenuItemOverflow(getString(R.string.rokid_bookmarks), R.drawable.rokid_menu_bookmarks,
                () -> showSavedPages(true)));
        if (saveBookmark != null) actions.add(saveBookmark);
        actions.get(0).inSection(R.string.rokid_group_saved);

        actions.add(new MenuItemOverflow(getString(R.string.rokid_tab_label),
                R.drawable.icon_tab, this::showTabChoices).withValue(String.valueOf(BrowserContainer.size()))
                .inSection(R.string.rokid_group_page));
        actions.addAll(page);
        String host = HelperUtils.domain(ninjaWebView.getUrl());
        if (!TextUtils.isEmpty(host) && host.contains(".")) {
            actions.add(new MenuItemOverflow(getString(R.string.rokid_site_controls),
                    R.drawable.icon_profile_standard, () -> startActivity(new Intent(this, Settings_Profile.class)
                    .putExtra(Settings_Profile.DOMAIN, host))));
        }

        actions.add(new MenuItemOverflow(getString(R.string.rokid_scroll), R.drawable.icon_down,
                () -> selectBrowserTarget(BrowserTarget.SCROLL)).inSection(R.string.rokid_group_navigation));
        actions.add(new MenuItemOverflow(getString(R.string.rokid_address), R.drawable.icon_search, this::openGlassesAddress));
        if (ninjaWebView.canGoBack() || hasParentTab()) {
            actions.add(new MenuItemOverflow(getString(R.string.rokid_previous_page), R.drawable.icon_browser_back, () -> {
                selectBrowserTarget(BrowserTarget.SCROLL);
                goToPreviousPage();
            }));
        }
        if (ninjaWebView.canGoForward()) {
            actions.add(new MenuItemOverflow(getString(R.string.rokid_forward), R.drawable.icon_browser_forward, () -> {
                selectBrowserTarget(BrowserTarget.SCROLL);
                ninjaWebView.goForward();
            }));
        }
        actions.add(new MenuItemOverflow(getString(R.string.rokid_history), R.drawable.icon_history,
                () -> showSavedPages(false)));
        actions.add(new MenuItemOverflow(getString(R.string.rokid_keyboard),
                R.drawable.icon_keyboard, this::showKeyboardSettings)
                .withValue(getString(sp.getBoolean(KeyboardLanguage.FULL, false)
                        ? R.string.rokid_full_keyboard : R.string.rokid_fast_swipe))
                .inSection(R.string.rokid_group_display));
        actions.add(new MenuItemOverflow(getString(R.string.rokid_page_zoom),
                R.drawable.rokid_menu_zoom, this::showPageZoom)
                .withValue(ninjaWebView.pageZoom() + "%"));
        boolean transparent = sp.getBoolean(NinjaWebView.TRANSPARENT, false);
        actions.add(new MenuItemOverflow(getString(R.string.rokid_transparent),
                R.drawable.rokid_menu_eye, () -> {
                    sp.edit().putBoolean(NinjaWebView.TRANSPARENT, !transparent).apply();
                    ninjaWebView.applyTransparency();
                }).withValue(getString(transparent ? R.string.rokid_transparent_on : R.string.rokid_transparent_off)));
        actions.add(new MenuItemOverflow(getString(R.string.rokid_font),
                R.drawable.icon_font, this::showTextSizes).withValue(ninjaWebView.getSettings().getTextZoom() + "%"));
        actions.add(new MenuItemOverflow(getString(R.string.rokid_display_position),
                R.drawable.rokid_menu_position, this::beginDisplayAdjustment));
        boolean desktop = sp.getBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, false);
        actions.add(new MenuItemOverflow(getString(R.string.rokid_default_website_view),
                desktop ? R.drawable.icon_desktop : R.drawable.icon_mobile, this::showWebsiteViewChoices)
                .withValue(getString(desktop ? R.string.rokid_website_view_desktop : R.string.rokid_website_view_mobile)));
        boolean pinned = sp.getBoolean(PIN_TOOLBAR, false);
        actions.add(new MenuItemOverflow(getString(pinned ? R.string.rokid_auto_hide : R.string.rokid_pin_toolbar),
                R.drawable.icon_display_position, () -> {
                    sp.edit().putBoolean(PIN_TOOLBAR, !pinned).apply();
                    selectBrowserTarget(BrowserTarget.SCROLL);
                }));
        actions.add(new MenuItemOverflow(getString(R.string.rokid_timing_settings),
                R.drawable.icon_settings, this::showTimingSettings).inSection(R.string.rokid_group_voice_timing));
        actions.add(new MenuItemOverflow(getString(R.string.rokid_voice_model),
                R.drawable.icon_microphone, this::showVoiceModelChoices));

        if (!sharing.isEmpty()) sharing.get(0).inSection(R.string.rokid_group_share);
        if (!browser.isEmpty()) browser.get(0).inSection(R.string.rokid_group_browser);
        actions.addAll(sharing);
        actions.addAll(browser);
        items.clear();
        items.addAll(actions);
    }

    private void showTabChoices() {
        List<MenuItemOverflow> tabs = new ArrayList<>();
        tabs.add(new MenuItemOverflow(getString(R.string.main_menu_new_tabOpen), R.drawable.icon_tab_plus, () -> {
            selectBrowserTarget(BrowserTarget.ADDRESS);
            addAlbum(getString(R.string.rokid_google_host), GOOGLE_HOME, true);
        }));
        for (AlbumController tab : BrowserContainer.list()) {
            String label = (tab == currentAlbumController ? "✓ " : "") + pageLabel(tab.getAlbumTitle(), tab.getAlbumUrl());
            tabs.add(new MenuItemOverflow(label, R.drawable.icon_tab, () -> {
                selectBrowserTarget(BrowserTarget.SCROLL);
                if (tab != currentAlbumController) showAlbum(tab);
            }));
        }
        showChoices(getString(R.string.rokid_tabs, BrowserContainer.size()), tabs, BrowserContainer.indexOf(currentAlbumController) + 1);
    }

    private String pageLabel(String title, String url) {
        return (TextUtils.isEmpty(title) ? url : title.replace('\n', ' ')) + "\n" + HelperUtils.domain(url);
    }

    private void showSavedPages(boolean bookmarks) {
        RecordAction records = new RecordAction(this);
        records.open(false);
        List<Record> pages;
        try {
            pages = bookmarks ? records.listBookmark(this, false, 0) : records.listHistory(this);
        } finally {
            records.close();
        }
        Collections.reverse(pages);
        List<MenuItemOverflow> choices = new ArrayList<>();
        for (Record page : pages) {
            String url = bookmarks ? page.getUrl() : BrowserUnit.restoreYouTubeHistoryUrl(page.getUrl());
            String title = url.equals(page.getUrl()) ? page.getTitle() : "YouTube";
            choices.add(new MenuItemOverflow(pageLabel(title, url),
                    bookmarks ? R.drawable.icon_bookmark : R.drawable.icon_history, () -> {
                selectBrowserTarget(BrowserTarget.SCROLL);
                ninjaWebView.loadUrl(url);
            }));
        }
        showChoices(getString(bookmarks ? R.string.rokid_bookmarks : R.string.rokid_history), choices, 0);
    }

    private void showPageZoom() {
        List<MenuItemOverflow> choices = new ArrayList<>();
        int selection = 0;
        for (int percent : new int[]{50, 75, 100, 120, 150}) {
            if (percent == ninjaWebView.pageZoom()) selection = choices.size();
            choices.add(new MenuItemOverflow(percent + "%", R.drawable.rokid_menu_zoom, () -> {
                ninjaWebView.setPageZoom(percent);
                selectBrowserTarget(BrowserTarget.SCROLL);
            }));
        }
        showChoices(getString(R.string.rokid_page_zoom), choices, selection);
    }

    private void showTextSizes() {
        List<MenuItemOverflow> choices = new ArrayList<>();
        int current = ninjaWebView.getSettings().getTextZoom();
        int selection = 0;
        for (String value : getResources().getStringArray(R.array.setting_values_font)) {
            int size = Integer.parseInt(value);
            if (size == current) selection = choices.size();
            choices.add(new MenuItemOverflow(value + "%", R.drawable.icon_font, () -> {
                sp.edit().putString("sp_fontSize", value).apply();
                ninjaWebView.getSettings().setTextZoom(size);
                selectBrowserTarget(BrowserTarget.SCROLL);
            }));
        }
        showChoices(getString(R.string.rokid_font), choices, selection);
    }

    private void showKeyboardSettings() {
        showKeyboardSettings(sp.getBoolean(KeyboardLanguage.FULL, false) ? 1 : 0);
    }

    private void showKeyboardSettings(int selected) {
        List<MenuItemOverflow> choices = new ArrayList<>();
        boolean full = sp.getBoolean(KeyboardLanguage.FULL, false);
        for (boolean mode : new boolean[]{false, true}) {
            choices.add(new MenuItemOverflow(getString(mode ? R.string.rokid_full_keyboard : R.string.rokid_fast_swipe),
                    mode == full ? R.drawable.icon_check : R.drawable.icon_keyboard, () -> {
                sp.edit().putBoolean(KeyboardLanguage.FULL, mode).apply();
                showKeyboardSettings();
            }));
        }
        List<KeyboardLanguage> enabled = KeyboardLanguage.enabled(sp);
        for (KeyboardLanguage language : KeyboardLanguage.values()) {
            boolean checked = enabled.contains(language);
            String label = switch (language) {
                case EN -> language.label;
                case AR -> "Arabic · " + language.label;
                case HE -> "Hebrew · " + language.label;
            };
            MenuItemOverflow item = new MenuItemOverflow(label, R.drawable.icon_web, () -> {
                if (checked && enabled.size() == 1) {
                    CatToast.show(this, R.string.rokid_keyboard_required, 2);
                } else {
                    sp.edit().putBoolean(language.preference(), !checked).apply();
                }
                showKeyboardSettings(2 + language.ordinal());
            }).withValue(checked ? "On" : "Off");
            if (language == KeyboardLanguage.EN) item.inSection(R.string.rokid_keyboard_languages);
            choices.add(item);
        }
        showChoices(getString(R.string.rokid_keyboard), choices, selected);
    }

    private void showTimingSettings() {
        int voiceSeconds = sp.getInt(VOICE_TIMEOUT_SECONDS, 10);
        int screenSeconds = screenTimeoutSeconds();
        showChoices(getString(R.string.rokid_timing_settings), List.of(
                new MenuItemOverflow(getString(R.string.rokid_timing_value,
                        getString(R.string.rokid_voice_timeout), timeoutLabel(voiceSeconds)),
                        R.drawable.icon_microphone, () -> showTimeoutChoices(R.string.rokid_voice_timeout,
                        R.drawable.icon_microphone, VOICE_TIMEOUT_OPTIONS, voiceSeconds, seconds ->
                                sp.edit().putInt(VOICE_TIMEOUT_SECONDS, seconds).apply())),
                new MenuItemOverflow(getString(R.string.rokid_timing_value,
                        getString(R.string.rokid_screen_timeout), timeoutLabel(screenSeconds)),
                        R.drawable.icon_display_position, () -> showTimeoutChoices(R.string.rokid_screen_timeout,
                        R.drawable.icon_display_position, SCREEN_TIMEOUT_OPTIONS, screenSeconds, seconds -> {
                            sp.edit().putBoolean("sp_screenOn", seconds == -1)
                                    .putInt(SCREEN_AWAKE_SECONDS, Math.max(0, seconds)).apply();
                            refreshScreenTimeout();
                        }))), 0);
    }

    private void showVoiceModelChoices() {
        WhisperModel.Variant current = WhisperModel.selected(sp);
        List<MenuItemOverflow> choices = new ArrayList<>();
        for (WhisperModel.Variant model : WhisperModel.Variant.values()) {
            String status = WhisperModel.status(this, model, model == current, voiceSearch.isLoaded(model));
            choices.add(new MenuItemOverflow(getString(model.label) + "\n" + status, R.drawable.icon_microphone,
                    () -> showModelActions(model)));
        }
        showChoices(getString(R.string.rokid_voice_model), choices, current.ordinal());
        // Returning from Settings starts a fresh warm-up. Update the row in place
        // without stealing the selection if the wearer has already moved on.
        AlertDialog picker = dialog_overflow;
        voiceSearch.afterPendingWork(() -> {
            if (!picker.isShowing() || !voiceSearch.isLoaded(current)) return;
            int index = current.ordinal();
            String label = getString(current.label) + "\n" + WhisperModel.status(this, current, true, true);
            MenuItemOverflow item = choices.get(index);
            if (label.equals(item.getTitle())) return;
            choices.set(index, new MenuItemOverflow(label, item.getIconResId(), item.getAction()));
            RecyclerView rows = picker.findViewById(R.id.recyclerView);
            rows.getAdapter().notifyItemChanged(index);
        });
    }

    private void showModelActions(WhisperModel.Variant model) {
        boolean saved = WhisperModel.isDownloaded(this, model);
        boolean partial = WhisperModel.hasPartial(this, model);
        List<MenuItemOverflow> actions = new ArrayList<>();
        if (saved) {
            actions.add(new MenuItemOverflow(getString(R.string.rokid_model_use), R.drawable.icon_microphone,
                    () -> useModel(model)));
        } else {
            actions.add(new MenuItemOverflow(getString(partial ? R.string.rokid_model_resume : R.string.rokid_model_download),
                    R.drawable.icon_download, () -> downloadModel(model, false)));
            if (model != WhisperModel.selected(sp)) {
                actions.add(new MenuItemOverflow(getString(partial ? R.string.rokid_model_resume_use : R.string.rokid_model_download_use),
                        R.drawable.icon_microphone, () -> downloadModel(model, true)));
            }
        }
        if (saved || partial) {
            String label = getString(saved ? R.string.rokid_model_delete : R.string.rokid_model_discard);
            actions.add(new MenuItemOverflow(label, R.drawable.icon_delete, () -> {
                showChoices(getString(R.string.rokid_model_confirm_delete, getString(model.modelName)), List.of(
                        new MenuItemOverflow(getString(R.string.app_cancel), android.R.drawable.ic_menu_close_clear_cancel,
                                () -> showModelActions(model)),
                        new MenuItemOverflow(label, R.drawable.icon_delete, () -> deleteModel(model))), 0);
                dialog_overflow.setOnCancelListener(ignored -> showModelActions(model));
            }));
        }
        showChoices(getString(model.label), actions, 0);
        dialog_overflow.setOnCancelListener(ignored -> showVoiceModelChoices());
    }

    private void useModel(WhisperModel.Variant model) {
        WhisperModel.select(sp, model);
        if (!voiceSearch.isLoaded(model)) {
            voiceSearch.stop();
            voiceSearch.warm(model);
        }
    }

    private void downloadModel(WhisperModel.Variant model, boolean select) {
        VoiceDialog ui = new VoiceDialog(model.label, R.string.rokid_model_connecting, this::showVoiceModelChoices);
        ui.start(model, () -> voiceSearch.download(model, ui, () -> {
            if (!ui.dialog.isShowing()) return;
            if (select || model == WhisperModel.selected(sp)) useModel(model);
            ui.dialog.dismiss();
        }));
    }

    private void deleteModel(WhisperModel.Variant model) {
        voiceSearch.delete(model, deleted -> {
            if (!deleted) {
                CatToast.show(this, R.string.rokid_model_delete_error, 3);
                voiceSearch.warm(WhisperModel.selected(sp));
            } else if (model == WhisperModel.selected(sp)) {
                WhisperModel.Variant replacement = null;
                for (WhisperModel.Variant candidate : WhisperModel.Variant.values()) {
                    if (WhisperModel.isDownloaded(this, candidate)) {
                        replacement = candidate;
                        break;
                    }
                }
                if (replacement == null) {
                    WhisperModel.select(sp, WhisperModel.Variant.FAST);
                    CatToast.show(this, R.string.rokid_model_no_saved, 3);
                } else useModel(replacement);
            }
            showVoiceModelChoices();
        });
    }

    private void showWebsiteViewChoices() {
        boolean desktop = sp.getBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, false);
        showChoices(getString(R.string.rokid_default_website_view), List.of(
                new MenuItemOverflow(getString(R.string.rokid_website_view_mobile), R.drawable.icon_mobile,
                        () -> setDefaultWebsiteView(false)),
                new MenuItemOverflow(getString(R.string.rokid_website_view_desktop), R.drawable.icon_desktop,
                        () -> setDefaultWebsiteView(true))), desktop ? 1 : 0);
    }

    private void setDefaultWebsiteView(boolean desktop) {
        SharedPreferences.Editor editor = sp.edit().putBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, desktop);
        if (desktop && !sp.getBoolean(NinjaWebView.DEFAULT_DESKTOP_PREF, false)) {
            editor.remove(NinjaWebView.PAGE_ZOOM);
        }
        editor.apply();
        if (ninjaWebView != null) ninjaWebView.refreshDefaultWebsiteView();
    }

    private void showTimeoutChoices(int title, int icon, int[] options, int current,
                                    java.util.function.IntConsumer save) {
        List<MenuItemOverflow> choices = new ArrayList<>();
        int selected = 0;
        for (int seconds : options) {
            if (seconds == current) selected = choices.size();
            choices.add(new MenuItemOverflow(timeoutLabel(seconds), icon, () -> save.accept(seconds)));
        }
        showChoices(getString(title), choices, selected);
    }

    private String timeoutLabel(int seconds) {
        if (seconds == 0) return getString(R.string.rokid_timeout_device);
        if (seconds < 0) return getString(R.string.rokid_timeout_keep_awake);
        if (seconds >= 60) {
            int minutes = seconds / 60;
            return getResources().getQuantityString(R.plurals.rokid_timeout_minutes, minutes, minutes);
        }
        return getResources().getQuantityString(R.plurals.rokid_timeout_seconds, seconds, seconds);
    }

    private void showChoices(String title, List<MenuItemOverflow> choices, int selected) {
        if (choices.isEmpty()) {
            CatToast.show(this, R.string.rokid_empty, 1);
            return;
        }
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this, R.style.RokidDialog);
        RecyclerView rows = new RecyclerView(builder.getContext());
        rows.setId(R.id.recyclerView);
        rows.setLayoutManager(new LinearLayoutManager(this));
        View heading = View.inflate(builder.getContext(), R.layout.rokid_menu_heading, null);
        ((TextView) heading.findViewById(R.id.menuHeading)).setText(title);
        AlertDialog menu = builder.setCustomTitle(heading).setView(rows).create();
        dialog_overflow = menu;
        AdapterMenuOverflow adapter = new AdapterMenuOverflow(choices, true, item -> {
            menu.dismiss();
            item.getAction().run();
        });
        rows.setAdapter(adapter);
        menu.show();
        configureOverflowNavigation(menu, rows, adapter, false);
        adapter.select(selected);
        rows.scrollToPosition(selected);
    }

    private void showDownloads() {
        try {
            startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS));
            return;
        } catch (ActivityNotFoundException ignored) {
            // The Rokid firmware has DownloadManager but no Downloads activity.
            showDownloadedFiles();
        }
    }

    private void showDownloadedFiles() {
        DownloadManager downloads = getSystemService(DownloadManager.class);
        if (downloads == null) {
            CatToast.show(this, R.string.rokid_no_file_viewer, 1);
            return;
        }
        List<MenuItemOverflow> choices = new ArrayList<>();
        try (Cursor cursor = downloads.query(new DownloadManager.Query()
                .setFilterByStatus(DownloadManager.STATUS_SUCCESSFUL))) {
            if (cursor != null) {
                int id = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID);
                int title = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE);
                while (cursor.moveToNext()) {
                    long downloadId = cursor.getLong(id);
                    choices.add(new MenuItemOverflow(cursor.getString(title), R.drawable.icon_download, () -> {
                        Uri file = downloads.getUriForDownloadedFile(downloadId);
                        if (file == null) {
                            CatToast.show(this, R.string.rokid_no_file_viewer, 1);
                            return;
                        }
                        String type = downloads.getMimeTypeForDownloadedFile(downloadId);
                        Intent open = new Intent(Intent.ACTION_VIEW)
                                .setDataAndType(file, type)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        if (type != null && (type.startsWith("text/") || type.equals("application/json")
                                || type.equals("application/xml"))) {
                            // Open local text in this tab stack without a second activity launch.
                            dispatchIntent(open);
                            return;
                        }
                        try {
                            startActivity(open);
                        } catch (ActivityNotFoundException unavailable) {
                            CatToast.show(this, R.string.rokid_no_file_viewer, 1);
                        }
                    }));
                }
            }
        }
        showChoices(getString(R.string.menu_download), choices, 0);
    }

    private void openWith(String url) {
        Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        if (getPackageManager().queryIntentActivities(view, PackageManager.MATCH_DEFAULT_ONLY).stream()
                .noneMatch(handler -> !getPackageName().equals(handler.activityInfo.packageName))) {
            CatToast.show(this, R.string.rokid_no_link_viewer, 1);
            return;
        }
        Intent chooser = Intent.createChooser(view, getString(R.string.menu_shareOpenWith));
        chooser.putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS,
                new ComponentName[]{new ComponentName(this, BrowserActivity.class)});
        startActivity(chooser);
    }

    private void configureDisplaySlider() {
        final android.widget.SeekBar slider = findViewById(R.id.display_position_slider);
        slider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar view, int position, boolean fromUser) {
                if (fromUser && adjustingDisplay) setDisplayOffset(position - displayLimit);
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar view) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar view) {}
        });
        findViewById(R.id.display_position_center).setOnClickListener(view -> setDisplayOffset(0));
        findViewById(R.id.display_position_done).setOnClickListener(view -> finishDisplayAdjustment(true));
    }

    private void beginDisplayAdjustment() {
        if (fullPage) selectBrowserTarget(BrowserTarget.ADDRESS);
        originalDisplayOffset = displayOffset;
        adjustingDisplay = true;
        closeGlassesKeyboard();
        findViewById(R.id.display_adjustment).setVisibility(VISIBLE);
        syncDisplaySlider();
    }

    private void finishDisplayAdjustment(boolean save) {
        if (!adjustingDisplay) return;
        adjustingDisplay = false;
        findViewById(R.id.display_adjustment).setVisibility(GONE);
        if (save) sp.edit().putInt("glasses_display_offset", displayOffset).apply();
        else setDisplayOffset(originalDisplayOffset);
    }

    private void setDisplayOffset(int position) {
        displayOffset = Math.max(-displayLimit, Math.min(displayLimit, position));
        final View hud = findViewById(R.id.main);
        final WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(hud);
        if (insets != null) applyDisplayInsets(hud, insets);
        else hud.requestApplyInsets();
        syncDisplaySlider();
    }

    private void applyDisplayInsets(View hud, WindowInsetsCompat insets) {
        Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
        int bottom = Math.max(bars.bottom, insets.getInsets(WindowInsetsCompat.Type.ime()).bottom);
        int height = hud.getHeight() > 0 ? hud.getHeight() : getResources().getDisplayMetrics().heightPixels;
        int availableDp = Math.round((height - bars.top - bottom) / getResources().getDisplayMetrics().density);
        // Clamp older offsets to the nearest edge of the enlarged viewport.
        displayLimit = Math.min(MAX_DISPLAY_OFFSET_DP, Math.max(0, availableDp / 6));
        displayOffset = Math.max(-displayLimit, Math.min(displayLimit, displayOffset));
        int margin = fullPage ? 0 : glassesPixels(displayLimit);
        int shift = fullPage ? 0 : glassesPixels(displayOffset);
        hud.setPadding(bars.left, bars.top + margin + shift, bars.right, bottom + margin - shift);
        if (adjustingDisplay) syncDisplaySlider();
    }

    private void syncDisplaySlider() {
        final android.widget.SeekBar slider = findViewById(R.id.display_position_slider);
        slider.setMax(2 * displayLimit);
        slider.setProgress(displayOffset + displayLimit);
    }

    private int hudBottomPadding() {
        return findViewById(R.id.main).getPaddingBottom();
    }

    private void shiftCenteredWindow(Window window) {
        final WindowManager.LayoutParams params = window.getAttributes();
        params.y = glassesPixels(displayOffset);
        window.setAttributes(params);
    }

    private void configureOverflowNavigation(AlertDialog menu, RecyclerView rows, AdapterMenuOverflow adapter, boolean grouped) {
        Window window = Objects.requireNonNull(menu.getWindow());
        window.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        WindowCompat.getInsetsController(window, window.getDecorView()).hide(WindowInsetsCompat.Type.systemBars());
        window.setBackgroundDrawableResource(android.R.color.black);
        final View hud = findViewById(R.id.main);
        window.setGravity(Gravity.BOTTOM);
        WindowManager.LayoutParams layout = window.getAttributes();
        layout.y = hud.getPaddingBottom();
        layout.width = WindowManager.LayoutParams.MATCH_PARENT;
        layout.height = hud.getHeight() - hud.getPaddingTop() - hud.getPaddingBottom();
        window.setAttributes(layout);
        rows.setBackgroundColor(Color.BLACK);
        rows.setPadding(glassesPixels(10), 0, glassesPixels(10), 0);
        rows.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rows.setDefaultFocusHighlightEnabled(false);
        rows.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        rows.setItemAnimator(null);
        // Do not leave the first few pixels of another row or a lone heading on the HUD.
        rows.getViewTreeObserver().addOnPreDrawListener(() -> {
            for (int i = 0; i < rows.getChildCount(); i++) {
                View item = rows.getChildAt(i);
                boolean fits = item.getTop() >= 0 && item.getBottom() <= rows.getHeight();
                item.setVisibility(fits || item.isSelected() ? VISIBLE : View.INVISIBLE);
            }
            return true;
        });
        adapter.select(0);
        GlassesDirectionKeys keys = new GlassesDirectionKeys();
        class MenuNavigation extends RecyclerView.SimpleOnItemTouchListener {
            private boolean touchActive;
            private float touchX, touchY;
            private long lastTouch = -100;

            @Override public boolean onInterceptTouchEvent(@NonNull RecyclerView view, @NonNull MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) refreshScreenTimeout();
                if (GlassesPointer.isDirectPointer(event)
                        || (!rokidTouchpad && !event.isFromSource(InputDevice.SOURCE_TOUCHPAD))
                        || event.getActionMasked() != MotionEvent.ACTION_DOWN) return false;
                touchActive = true;
                touchX = event.getX();
                touchY = event.getY();
                return true;
            }

            @Override public void onTouchEvent(@NonNull RecyclerView view, @NonNull MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_UP -> {
                        if (!touchActive) return;
                        touchActive = false;
                        lastTouch = event.getEventTime();
                        float x = event.getX() - touchX;
                        float y = event.getY() - touchY;
                        float delta = Math.abs(x) > Math.abs(y) ? x : y;
                        if (Math.abs(delta) < glassesPixels(24)) adapter.clickSelected();
                        else {
                            int step = delta < 0 ? -1 : 1;
                            if (keys.takeTouch(step, event.getDownTime(), lastTouch)) move(step);
                        }
                    }
                    case MotionEvent.ACTION_CANCEL -> touchActive = false;
                }
            }

            private boolean onKey(KeyEvent event) {
                int code = event.getKeyCode();
                if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                        || code == KeyEvent.KEYCODE_BUTTON_A || code == KeyEvent.KEYCODE_SPACE) {
                    if (!touchActive && event.getEventTime() - lastTouch > 65
                            && event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) adapter.clickSelected();
                    return true;
                }
                int step = GlassesDirectionKeys.direction(event);
                if (step == 0) return false;
                if (!touchActive && keys.take(event)) move(step);
                return true;
            }

            private void move(int step) {
                int next = Math.max(0, Math.min(adapter.getItemCount() - 1, adapter.getSelection() + step));
                if (next == adapter.getSelection()) return;
                adapter.select(next);
                // Leave adjacent actions in view, including their group headings.
                if (grouped && rows.getHeight() >= glassesPixels(250)
                        && rows.getLayoutManager() instanceof LinearLayoutManager list) {
                    list.scrollToPositionWithOffset(Math.max(0, next - 2), 0);
                } else {
                    rows.scrollToPosition(next);
                }
            }
        }
        MenuNavigation navigation = new MenuNavigation();
        rows.addOnItemTouchListener(navigation);
        menu.setOnKeyListener((dialog, code, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN) refreshScreenTimeout();
            return navigation.onKey(event);
        });
    }

    private int glassesPixels(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private void bindToolbarButton(int id, BrowserTarget target) {
        findViewById(id).setOnClickListener(view -> {
            if (target != BrowserTarget.MOUSE && isToolbarMouseActive()) toggleGlassesMouse();
            selectBrowserTarget(target);
            tapPage();
        });
    }

    private void updatePageBounds() {
        boolean reading = browserTarget == BrowserTarget.FULL_PAGE
                || (browserTarget == BrowserTarget.SCROLL && !sp.getBoolean(PIN_TOOLBAR, false));
        boolean expand = reading
                && (searchOnSiteLayout == null || searchOnSiteLayout.getVisibility() != VISIBLE)
                && (ninjaWebView == null || !ninjaWebView.needsReload());
        if (expand == fullPage) return;
        fullPage = expand;
        findViewById(R.id.browser_toolbar).setVisibility(fullPage ? GONE : VISIBLE);
        RelativeLayout.LayoutParams layout = (RelativeLayout.LayoutParams) contentFrame.getLayoutParams();
        layout.bottomMargin = fullPage ? 0 : getResources().getDimensionPixelSize(R.dimen.browser_bar_height);
        contentFrame.setLayoutParams(layout);
        View hud = findViewById(R.id.main);
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(hud);
        if (insets != null) applyDisplayInsets(hud, insets);
        else hud.requestApplyInsets();
        if (fullPage) glassesMouse.start();
        else glassesMouse.stop();
    }

    private void updateToolbarSelection() {
        updatePageBounds();
        int hint = switch (browserTarget) {
            case ADDRESS -> R.string.rokid_address_hint;
            case MICROPHONE -> R.string.rokid_voice_search;
            case MENU -> R.string.rokid_browser_menu;
            case BACK -> R.string.rokid_previous_page;
            case REFRESH -> R.string.rokid_refresh_page;
            case MOUSE -> R.string.rokid_mouse_on;
            case FULL_SCREEN_BUTTON -> R.string.rokid_full_screen;
            case SCROLL, FULL_PAGE -> ninjaWebView != null && ninjaWebView.needsReload()
                    ? R.string.rokid_reload_tab : R.string.rokid_scroll_hint;
        };
        ((TextView) findViewById(R.id.rokid_hint)).setText(glassesMouse.isActive() ? R.string.rokid_mouse_hint : hint);
        findViewById(R.id.appBar).setSelected(browserTarget == BrowserTarget.ADDRESS);
        findViewById(R.id.rokid_omnibox_mic).setSelected(browserTarget == BrowserTarget.MICROPHONE);
        findViewById(R.id.rokid_omnibox_menu).setSelected(browserTarget == BrowserTarget.MENU);
        findViewById(R.id.rokid_omnibox_back).setSelected(browserTarget == BrowserTarget.BACK);
        findViewById(R.id.rokid_omnibox_refresh).setSelected(browserTarget == BrowserTarget.REFRESH);
        View mouseButton = findViewById(R.id.rokid_omnibox_mouse);
        mouseButton.setSelected(browserTarget == BrowserTarget.MOUSE || glassesMouse.isActive());
        mouseButton.setContentDescription(getString(glassesMouse.isActive() ? R.string.rokid_mouse_off : R.string.rokid_mouse_on));
        findViewById(R.id.rokid_omnibox_full_screen).setSelected(browserTarget == BrowserTarget.FULL_SCREEN_BUTTON);
    }

    @SuppressLint("UnsafeOptInUsageError")
    @Override
    public void updateOmniBox() {
        if (!(currentAlbumController instanceof NinjaWebView)) return;
        ninjaWebView = (NinjaWebView) currentAlbumController;

        // 1. Live-URL aus unserem neuen Echtzeit-Getter holen
        final String url = ninjaWebView.getAlbumUrl();
        if (TextUtils.isEmpty(url) || !ninjaWebView.isForeground()) return;

        ninjaWebView.initPreferences(url);

        // 2. Lesezeichen-Icon prüfen, falls gerade der Lesezeichen-Reiter in der Overview aktiv ist
        if (getString(R.string.album_title_bookmarks).equals(overViewTab)) {
            final RecordAction action = new RecordAction(context);
            try {
                action.open(true);
                final boolean isBookmarked = action.checkUrl(url, RecordUnit.TABLE_BOOKMARK);
                fab_overview.setImageResource(isBookmarked ? R.drawable.icon_bookmark_added : R.drawable.icon_bookmark);
            } catch (final Exception e) {
                Log.e("BrowserActivity", "Bookmark-Check Error: " + e.getMessage());
            } finally {
                action.close();
            }
        }

        // 4. Tab-Badges aktualisieren
        updateTabBadges();

        // 5. Profil-Icon, Titel & URL in Echtzeit setzen
        setProfileIcon(fab_menu, url);

        final String rawTitle = ninjaWebView.getAlbumTitle();
        final String displayTitle = TextUtils.isEmpty(rawTitle) ? HelperUtils.domain(url) : rawTitle;
        if (!displayTitle.contentEquals(appBar_title.getText())) {
            appBar_title.setText(displayTitle);
        }

        final TextView overflowURL = findViewById(R.id.appbar_URL);
        final String googleQuery = googleQueryFromUrl(url);
        final String addressLabel = !googleQuery.isEmpty() ? googleQuery
                : isGoogleHome(url) ? getString(R.string.rokid_google_host)
                : "https".equals(Uri.parse(url).getScheme()) ? HelperUtils.domain(url) : url;
        if (overflowURL != null && !addressLabel.contentEquals(overflowURL.getText())) {
            overflowURL.setText(addressLabel);
        }

        // 6. Live-Favicon flackerfrei setzen (nutzt das Tag des ImageViews aus FaviconHelper)
        final Bitmap liveIcon = ninjaWebView.getFavicon();
        final ImageView appBarIcon = contentView.findViewById(R.id.icon_start);

        if (appBarIcon != null) {
            if (liveIcon != null && !liveIcon.isRecycled()) {
                // Echtes Live-Icon ist da -> sofort setzen und URL als Tag speichern
                appBarIcon.setTag(url);
                appBarIcon.setImageBitmap(liveIcon);
            } else if (!Objects.equals(url, appBarIcon.getTag())) {
                // Neue URL, die noch kein Live-Icon hat -> EINMALIG über FaviconHelper laden
                // (setzt das Cat-Mode-/Broken-Fallback und lädt dann aus der DB)
                FaviconHelper.setFavicon(context, contentView, url, R.id.icon_start);
            }
        }
    }

    @androidx.annotation.OptIn(markerClass = com.google.android.material.badge.ExperimentalBadgeUtils.class)
    public void updateTabBadges() {
        final int tabCount = BrowserContainer.size();
        final boolean showBadge = tabCount > 1;
        if (badgeDrawable != null) {
            badgeDrawable.setVisible(showBadge);
            if (showBadge) {
                badgeDrawable.setNumber(tabCount);
            }
            if (fab_overview != null) {
                BadgeUtils.attachBadgeDrawable(badgeDrawable, fab_overview);
            }
        }
        if (bottom_navigation != null) {
            bottom_navigation.getOrCreateBadge(R.id.page_0).setNumber(tabCount);
        }
    }

    public void reloadWebview () {
        if (ninjaWebView != null) ninjaWebView.reload();
    }

    private void initSearchOnSite () {
        searchOnSiteLayout = findViewById(R.id.searchOnSiteLayout);
        searchOnSiteInput = findViewById(R.id.searchOnSite_input);

        final Button searchOnSite_buttonClose = findViewById(R.id.searchOnSite_buttonClose);
        final TextInputLayout searchOnSite_textField  = findViewById(R.id.searchOnSite_textField);
        assert null != searchOnSite_textField;
        searchOnSite_buttonClose.setOnClickListener(v -> {
            if (!TextUtils.isEmpty(searchOnSiteInput.getText())) searchOnSiteInput.setText("");
            else goToPreviousPage();
        });
        searchOnSite_textField.setStartIconOnClickListener(v -> ((NinjaWebView) currentAlbumController).findNext(false));
        searchOnSite_textField.setEndIconOnClickListener(v -> ((NinjaWebView) currentAlbumController).findNext(true));
        searchOnSiteInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(final CharSequence s, final int start, final int count, final int after) { }
            @Override
            public void onTextChanged(final CharSequence s, final int start, final int before, final int count) { }
            @Override
            public void afterTextChanged(final Editable s) { if (null != currentAlbumController) ((NinjaWebView) currentAlbumController).findAllAsync(s.toString()); }
        });
    }
    public void initSearch() {
        final View scrollDividerBottom = dialogViewSearch.findViewById(R.id.scrollDividerBottom);
        final View scrollDividerTop = dialogViewSearch.findViewById(R.id.scrollDividerTop);
        assert null != scrollDividerBottom;
        assert null != scrollDividerTop;

        // 1. RecyclerView so konfigurieren, dass sie am Boden klebt
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        list_search.setLayoutManager(layoutManager);

        if (list_search.getItemAnimator() instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) list_search.getItemAnimator()).setSupportsChangeAnimations(false);
        }

        final RecordAction action = new RecordAction(this);
        final List<Record> list = action.listEntries(activity);

        // 2. Adapter mit Klick- und Long-Click-Listener erstellen
        adapterSearch = new AdapterSearch(this, R.layout.item_list, list, new AdapterSearch.OnSearchItemClickListener() {
            @Override
            public void onItemClick(AdapterSearch.CompleteItem item) {
                selectBrowserTarget(BrowserTarget.SCROLL);
                ninjaWebView.loadUrl(item.getUrl());
                hideSearch();
            }

            @Override
            public void onItemLongClick(View anchorView, AdapterSearch.CompleteItem item) {
                showOverflow(dialogSearch, 2, item.getTitle(), item.getUrl(), null, null, 0);
            }
        });

        // 3. Ersetzt TRANSCRIPT_MODE_ALWAYS_SCROLL: Scrollt bei neuen Treffern automatisch ganz nach unten
        adapterSearch.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
            @Override
            public void onChanged() {
                int count = adapterSearch.getItemCount();
                if (count > 0) {
                    list_search.scrollToPosition(count - 1);
                }
            }
        });

        list_search.setAdapter(adapterSearch);
        HelperUtils.setupDialogDividers(list_search, scrollDividerTop, scrollDividerBottom);
    }

    private void showOverview() {
        initOverview();
        dialogOverview.show();
    }

    public void hideSearch() {
        dialogSearch.cancel();
        if (dialogCustomSearches != null) {
            dialogCustomSearches.cancel();
        }
    }

    public void hideOverview() {
        dialogOverview.cancel();
    }

    private void setSelectedTab() {
        if (overViewTab.equals(getString(R.string.album_title_tab))) bottom_navigation.setSelectedItemId(R.id.page_0);
        else if (overViewTab.equals(getString(R.string.album_title_bookmarks)))
            bottom_navigation.setSelectedItemId(R.id.page_2);
        else if (overViewTab.equals(getString(R.string.album_title_history))) bottom_navigation.setSelectedItemId(R.id.page_3);
    }

    private List<MenuItemOverflow> loadSelectedFromStorage() {
        final SharedPreferences prefs = getSharedPreferences(Settings_Menu.PREF_NAME, MODE_PRIVATE);
        final String jsonString = prefs.getString(Settings_Menu.KEY_LIST, null);
        final List<MenuItemOverflow> selected = new ArrayList<>();

        if (null != jsonString) {
            try {
                final org.json.JSONArray jsonArray = new org.json.JSONArray(jsonString);
                for (int i = 0; i < jsonArray.length(); i++) {
                    final org.json.JSONObject jsonObject = jsonArray.getJSONObject(i);
                    if (jsonObject.optBoolean("isSelected", true)) {

                        // SPRACHSICHER: Wir holen uns die ID und den Titel direkt
                        final String title = jsonObject.optString("title", "");
                        int iconResId = jsonObject.optInt("iconResId", 0);

                        // Falls beim ersten Laden das Icon im JSON noch 0 ist,
                        // mappen wir es einmalig sicher über den Ressourcen-String-Key statt dem übersetzten Text.
                        if (0 == iconResId) {
                            iconResId = getIconByResourceKey(title);
                        }

                        selected.add(new MenuItemOverflow(title, iconResId, true));
                    }
                }
            } catch (final org.json.JSONException e) {
                android.util.Log.e("Storage", "Fehler beim Laden der Selektionen", e);
            }
        }
        return selected;
    }

    public void removeItemByIcon(final int targetIconResId, final List<MenuItemOverflow> selectedItemsList, final AdapterMenuOverflow adapter) {
        int indexToRemove = -1;
        // 1. Position des Elements anhand der Icon-ID im aktuellen Grid finden
        for (int i = 0; i < selectedItemsList.size(); i++) {
            if (selectedItemsList.get(i).getIconResId() == targetIconResId) {
                indexToRemove = i;
                break;
            }
        }
        // Wenn das Element im aktuellen Grid existiert
        if (-1 != indexToRemove) {
            // 2. Aus der Liste für die Anzeige entfernen
            selectedItemsList.remove(indexToRemove);
            // 3. Den Adapter über das Entfernen informieren (zeigt eine schöne Animation)
            if (null != adapter) {
                adapter.notifyItemRemoved(indexToRemove);
            }
        }
    }

    /**
     * Ersetzt dein altes getIconForTitle.
     * Falls du Einträge initial mappen musst, übergibst du hier am besten
     * den unübersetzbaren XML-Namen (z.B. "menu_openFav") statt dem übersetzten Text!
     */
    private int getIconByResourceKey(final String resourceKey) {
        if (null == resourceKey) return 0;

        return switch (resourceKey) {
            case "menu_openFav" -> R.drawable.icon_fav;
            case "main_menu_new_tabOpen" -> R.drawable.icon_tab_plus;
            case "main_menu_new_tab" -> R.drawable.icon_tab_background;
            case "menu_other_searchSite" -> R.drawable.icon_search_site;
            case "menu_closeTab" -> R.drawable.icon_tab_remove;
            case "menu_reload" -> R.drawable.icon_refresh;
            case "menu_share_link" -> R.drawable.icon_share;
            case "menu_shareClipboard" -> R.drawable.icon_clipboard;
            case "dialog_postOnWebsite" -> R.drawable.icon_post;
            case "menu_save_bookmark" -> R.drawable.icon_bookmark;
            case "menu_save_pdf" -> R.drawable.icon_file;
            case "menu_save_as" -> R.drawable.icon_menu_save;
            case "menu_shareOpenWith" -> R.drawable.icon_share_open_with;
            case "menu_download" -> R.drawable.icon_download;
            case "menu_quit" -> R.drawable.icon_close;
            case "setting_label" -> R.drawable.icon_settings;
            case "menu_restart" -> R.drawable.icon_restart;
            case "menu_edit" -> R.drawable.icon_edit;
            case "menu_delete" -> R.drawable.icon_delete;
            case "menu_delete_entry" -> R.drawable.icon_delete_alt;
            case "app_help" -> R.drawable.icon_help;
            case "menu_fav" -> R.drawable.icon_fav_plus;
            default -> 0;
        };
    }

    private void setupEditSubMenu(final String title, final String url, final List<Record> recordList, final int location, final RecordAction action) {

        final MaterialAlertDialogBuilder builderSubMenuEdit = new MaterialAlertDialogBuilder(context);
        final View dialogViewSubMenu = View.inflate(context, R.layout.dialog_edit, null);

        final TextInputLayout editBottomLayout = dialogViewSubMenu.findViewById(R.id.editBottomLayout);
        final TextInputLayout editTopLayout = dialogViewSubMenu.findViewById(R.id.editTopLayout);
        editBottomLayout.setHint(activity.getString(R.string.dialog_URL_hint));
        editTopLayout.setHint(activity.getString(R.string.dialog_title_hint));

        final EditText editTop = dialogViewSubMenu.findViewById(R.id.editTop);
        final EditText editBottom = dialogViewSubMenu.findViewById(R.id.editBottom);
        editTop.setText(title);
        editBottom.setText(url);

        final MaterialCardView ib_icon = dialogViewSubMenu.findViewById(R.id.editIcon);
        final boolean isBookmark = overViewTab.equals(getString(R.string.album_title_bookmarks));
        ib_icon.setVisibility(isBookmark ? VISIBLE : GONE);

        ib_icon.setOnClickListener(v -> {
            final View dialogViewFilter = View.inflate(context, R.layout.dialog_menu, null);
            dialogViewFilter.findViewById(R.id.item_CardViewItem).setVisibility(View.GONE);

            final MaterialAlertDialogBuilder builderFilter = new MaterialAlertDialogBuilder(context)
                    .setView(dialogViewFilter)
                    .setTitle(R.string.setting_filter)
                    .setIcon(R.drawable.icon_filter)
                    .setPositiveButton(R.string.menu_delete, (dialog, which) -> {
                        newIcon = 0;
                        HelperUtils.setFilterIcons(context, ib_icon, newIcon);
                        dialog.dismiss();
                    })
                    .setNegativeButton(R.string.app_cancel, (dialog, which) -> dialog.dismiss());

            final AlertDialog dialogFilter = builderFilter.create();
            Objects.requireNonNull(dialogFilter.getWindow()).setGravity(Gravity.BOTTOM);

            final List<MenuItem> menuEditFilterList = new ArrayList<>();
            HelperUtils.addFilterItems(activity, menuEditFilterList);

            final AdapterMenu filterAdapter = new AdapterMenu(context, menuEditFilterList, true, (item, position) -> {
                newIcon = item.data();
                HelperUtils.setFilterIcons(context, ib_icon, newIcon);
                dialogFilter.dismiss();
            });
            HelperUtils.setupRecylerView(context, dialogViewFilter, adapter);
            HelperUtils.setupRecylerView(context, dialogViewFilter, filterAdapter);

            dialogFilter.show();
        });


        newIcon = recordList.get(location).getIconColor();
        HelperUtils.setFilterIcons(context, ib_icon, newIcon);

        builderSubMenuEdit.setPositiveButton(activity.getString(R.string.app_ok), (dialog2, which) -> {
            action.open(true);
            action.deleteURL(url, RecordUnit.TABLE_BOOKMARK);
            action.deleteURL(editBottom.getText().toString(), RecordUnit.TABLE_BOOKMARK);
            action.addBookmark(new Record(editTop.getText().toString(), editBottom.getText().toString(), 0, newIcon));
            CatToast.show(activity, R.string.app_done, 1);
            action.close();
            bottom_navigation.setSelectedItemId(R.id.page_2);
            dialog2.cancel();
        });

        builderSubMenuEdit.setNegativeButton(activity.getString(R.string.app_cancel), (dialog1, which) -> dialog1.cancel());
        builderSubMenuEdit.setView(dialogViewSubMenu);
        final Dialog dialogSubMenuEdit = builderSubMenuEdit.create();
        HelperUtils.setupCardView(activity, dialogViewSubMenu, title, url, ninjaWebView, null, dialogSubMenuEdit, true);
        Objects.requireNonNull(dialogSubMenuEdit.getWindow()).setGravity(Gravity.BOTTOM);
        dialogSubMenuEdit.show();
    }

    @SuppressLint("ClickableViewAccessibility")
    public void showOverflow(final Dialog dialog, final int hideMenu, final String title, final String url, AdapterRecord adapterRecord, final List<Record> recordList, final int location) {

        final boolean mainMenu = hideMenu == 0;
        final MaterialAlertDialogBuilder builder = mainMenu
                ? new MaterialAlertDialogBuilder(context, R.style.RokidDialog) : new MaterialAlertDialogBuilder(context);
        final View dialogView = View.inflate(mainMenu ? builder.getContext() : context, R.layout.dialog_menu, null);
        builder.setView(dialogView);
        dialog_overflow = builder.create();
        HelperUtils.setupCardView(HelperUtils.getActivity(context), dialogView, title, url, ninjaWebView, null, dialog_overflow, true);
        Objects.requireNonNull(dialog_overflow.getWindow()).setGravity(Gravity.BOTTOM);
        FaviconHelper.setFavicon(context, dialogView, url, R.id.icon_start);
        dialog_overflow.show();

        final String jsonReceived = getIntent().getStringExtra("SELECTED_DATA");
        List<MenuItemOverflow> selectedItemsList = new ArrayList<>();

        if (null != jsonReceived) {
            try {
                final org.json.JSONArray jsonArray = new org.json.JSONArray(jsonReceived);
                for (int i = 0; i < jsonArray.length(); i++) {
                    final org.json.JSONObject jsonObject = jsonArray.getJSONObject(i);
                    selectedItemsList.add(new MenuItemOverflow(
                            jsonObject.optString("title", ""),
                            jsonObject.optInt("iconResId", 0),
                            jsonObject.optBoolean("isSelected", true)
                    ));
                }
            } catch (final org.json.JSONException e) {
                android.util.Log.e("Intent", "Fehler beim Entpacken der Intent-Daten", e);
                selectedItemsList = loadSelectedFromStorage();
            }
        } else {
            selectedItemsList = loadSelectedFromStorage();
        }

        final RecyclerView recyclerView = dialogView.findViewById(R.id.recyclerView);
        final View scrollDividerTop = dialogView.findViewById(R.id.scrollDividerTop);
        final View scrollDividerBottom = dialogView.findViewById(R.id.scrollDividerBottom);
        assert null != scrollDividerTop;
        assert null != scrollDividerBottom;
        if (!mainMenu) HelperUtils.setupDialogDividers(recyclerView, scrollDividerTop, scrollDividerBottom);

        final int orientation = getResources().getConfiguration().orientation;
        final int spanCount = !mainMenu && Configuration.ORIENTATION_LANDSCAPE == orientation ? 2 : 1;
        recyclerView.setLayoutManager(new GridLayoutManager(this, spanCount));

        final int topSpacing = getResources().getDimensionPixelSize(R.dimen.spacing_medium);
        if (!mainMenu) recyclerView.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override
            public void getItemOffsets(@NonNull Rect outRect, @NonNull View view,
                                       @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                int position = parent.getChildAdapterPosition(view);
                if (position != RecyclerView.NO_POSITION && position < spanCount) {
                    outRect.top = topSpacing;
                }
            }
        });

        // Existing installations may have saved these actions in their menu JSON.
        selectedItemsList.removeIf(item -> "menu_sc".equals(item.getTitle())
                || ("menu_save_pdf".equals(item.getTitle())
                && !getPackageManager().hasSystemFeature(PackageManager.FEATURE_PRINTING)));
        for (final MenuItemOverflow item : selectedItemsList) {
            // Nutzt jetzt die sprachsicheren XML-Ressourcen-Keys statt übersetzter Texte
            final int iconRes = getIconByResourceKey(item.getTitle());
            if (0 != iconRes) {
                item.setIconResId(iconRes);
            }
        }

        if (mainMenu) {
            dialogView.setBackgroundColor(Color.BLACK);
            dialogView.findViewById(R.id.item_CardViewItem).setBackgroundColor(Color.BLACK);
            // Only the active row should be lit when navigating with hardware keys.
            View site = dialogView.findViewById(R.id.textGroup);
            site.setFocusable(false);
            site.setBackgroundColor(Color.BLACK);
            FloatingActionButton profile = dialogView.findViewById(R.id.buttonProfile);
            profile.setFocusable(false);
            profile.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            profile.setImageTintList(ColorStateList.valueOf(getColor(R.color.lens_green)));
            dialogView.findViewById(R.id.item_cardView).setVisibility(GONE);
            dialogView.findViewById(R.id.overflowURL).setVisibility(GONE);
            dialogView.findViewById(R.id.item_CardViewItem).setPadding(0, 0, 0, 0);
            TextView page = dialogView.findViewById(R.id.overflowTitle);
            String host = HelperUtils.domain(url);
            page.setText(TextUtils.isEmpty(host) ? title : host);
            selectedItemsList.removeIf(item -> switch (item.getTitle()) {
                case "menu_delete", "menu_delete_entry", "menu_edit" -> true;
                default -> false;
            });
            if (selectedItemsList.stream().noneMatch(item -> "setting_label".equals(item.getTitle()))) {
                selectedItemsList.add(new MenuItemOverflow("setting_label", R.drawable.icon_settings, true));
            }
            addPageActions(selectedItemsList);
        }

        @SuppressLint("NonConstantResourceId") final AdapterMenuOverflow adapter = new AdapterMenuOverflow(selectedItemsList, mainMenu, item -> {
            if (item.getAction() != null) {
                dialog_overflow.dismiss();
                item.getAction().run();
                return;
            }
            // The tab label can lag a redirect or a same-document route change.
            final String saveUrl = mainMenu ? ninjaWebView.getUrl() : url;
            final int resId = item.getIconResId();
            // Dialog nur schließen, wenn er nicht erst in postLink benötigt wird
            //if (resId != R.drawable.icon_post) dialog_overflow.dismiss();

            if (resId == R.drawable.icon_fav) {
                dialog_overflow.cancel();
                hideOverview();
                openFavorite();
            } else if (resId == R.drawable.icon_tab_plus || resId == R.drawable.icon_tab_background) {
                boolean foreground = (resId == R.drawable.icon_tab_plus);
                if (foreground && hideMenu == 2 && dialog != null) dialog.dismiss();
                String targetUrl = mainMenu ? GOOGLE_HOME : url;
                if (foreground) selectBrowserTarget(BrowserTarget.ADDRESS);
                addAlbum(HelperUtils.domain(url), targetUrl, foreground);
                dialog_overflow.cancel();
                hideOverview();
            } else if (resId == R.drawable.icon_refresh) {
                ninjaWebView.reload();
                dialog_overflow.cancel();
            } else if (resId == R.drawable.icon_tab_remove) {
                dialog_overflow.cancel();
                removeAlbum(currentAlbumController);
                if (BrowserContainer.size() < 2) hideOverview();
            } else if (resId == R.drawable.icon_close) {
                exitBrowser();
                dialog_overflow.cancel();
            } else if (resId == R.drawable.icon_bookmark) {
                if (TextUtils.isEmpty(saveUrl) || "about:blank".equals(saveUrl)) {
                    CatToast.show(this, R.string.rokid_save_website);
                } else {
                    saveBookmark(TextUtils.isEmpty(title) ? saveUrl : title, saveUrl);
                }
                dialog_overflow.cancel();
                hideOverview();
            } else if (resId == R.drawable.icon_file) {
                dialog_overflow.dismiss();
                PrintManager printManager = (PrintManager) getSystemService(PRINT_SERVICE);
                if (printManager != null && getPackageManager().hasSystemFeature(PackageManager.FEATURE_PRINTING)) {
                    String jobName = TextUtils.isEmpty(title) ? getString(R.string.app_name) : title;
                    printManager.print(jobName, ninjaWebView.createPrintDocumentAdapter(jobName),
                            new PrintAttributes.Builder().build());
                } else {
                    CatToast.show(this, R.string.rokid_print_unavailable, 1);
                }
            } else if (resId == R.drawable.icon_menu_save) {
                NinjaDownloadListener.saveAs(activity, ninjaWebView, url, null, null);
                dialog_overflow.cancel();
                hideOverview();
            } else if (resId == R.drawable.icon_fav_plus) {
                if (websiteAddress(saveUrl)) {
                    sp.edit().putString("favoriteURL", saveUrl).apply();
                    CatToast.show(this, getString(R.string.rokid_favorite_saved, HelperUtils.domain(saveUrl)));
                } else {
                    CatToast.show(this, R.string.rokid_save_website);
                }
                dialog_overflow.cancel();
                hideOverview();
            } else if (resId == R.drawable.icon_share) {
                shareLink(title, url);
                dialog_overflow.cancel();
                hideOverview();
            } else if (resId == R.drawable.icon_post) {
                postLink(title + ": " + url, dialog_overflow);
                dialog_overflow.cancel();
                hideOverview();
            } else if (resId == R.drawable.icon_clipboard) {
                copyLink(url);
                dialog_overflow.cancel();
                hideOverview();
            } else if (resId == R.drawable.icon_share_open_with) {
                dialog_overflow.cancel();
                openWith(url);
                hideOverview();
            } else if (resId == R.drawable.icon_search_site) {
                searchOnSite();
                dialog_overflow.cancel();
            } else if (resId == R.drawable.icon_download) {
                dialog_overflow.cancel();
                showDownloads();
            } else if (resId == R.drawable.icon_settings) {
                settingsLauncher.launch(new Intent(this, Settings_Activity.class));
                dialog_overflow.cancel();
            } else if (resId == R.drawable.icon_restart) {
                dialog_overflow.cancel();
                confirmRestart();
            } else if (resId == R.drawable.icon_help) {
                BrowserUnit.intentURL(this, Uri.parse("https://codeberg.org/Gaukler_Faun/FOSS_Browser/wiki"));
                dialog_overflow.cancel();
                hideOverview();
            } else if (resId == R.drawable.icon_delete) {
                showDatabaseDeleteSnackbar(dialogView, v -> {
                    RecordAction action = new RecordAction(context);
                    action.open(true);
                    action.deleteURL(url, RecordUnit.TABLE_BOOKMARK);
                    action.deleteURL(url, RecordUnit.TABLE_HISTORY);
                    action.close();
                    adapterSearch.removeItemByUrl(url);
                    dialog_overflow.cancel();
                });
            } else if (resId == R.drawable.icon_delete_alt) {
                showDatabaseDeleteSnackbar(dialogView, v -> {
                    if (location >= 0 && location < recordList.size()) {
                        Record record = recordList.get(location);
                        RecordAction action = new RecordAction(context);
                        action.open(true);
                        if (overViewTab.equals(getString(R.string.album_title_bookmarks))) {
                            action.deleteURL(record.getUrl(), RecordUnit.TABLE_BOOKMARK);
                        } else if (overViewTab.equals(getString(R.string.album_title_history))) {
                            action.deleteURL(record.getUrl(), RecordUnit.TABLE_HISTORY);
                        }
                        action.close();
                        // Element entfernen und gezielt die Lösch-Animation auslösen
                        recordList.remove(location);
                        adapterRecord.notifyItemRemoved(location);
                    }
                    dialog_overflow.cancel();
                });
            } else if (resId == R.drawable.icon_edit) {
                setupEditSubMenu(title, url, recordList, location, new RecordAction(context));
                dialog_overflow.cancel();
            }
        });

        recyclerView.setAdapter(adapter);

        if (0 != hideMenu) {
            removeItemByIcon(R.drawable.icon_fav, selectedItemsList, adapter);             // menu_openFav
            removeItemByIcon(R.drawable.icon_refresh, selectedItemsList, adapter);         // menu_reload
            removeItemByIcon(R.drawable.icon_restart, selectedItemsList, adapter);         // menu_restart
            removeItemByIcon(R.drawable.icon_close, selectedItemsList, adapter);           // menu_quit
            removeItemByIcon(R.drawable.icon_file, selectedItemsList, adapter);            // menu_save_pdf
            removeItemByIcon(R.drawable.icon_search_site, selectedItemsList, adapter);     // menu_other_searchSite
            removeItemByIcon(R.drawable.icon_settings, selectedItemsList, adapter);        // setting_label
            removeItemByIcon(R.drawable.icon_download, selectedItemsList, adapter);        // menu_download
            removeItemByIcon(R.drawable.icon_help, selectedItemsList, adapter);            // app_help
            removeItemByIcon(R.drawable.icon_tab_remove, selectedItemsList, adapter);      // menu_closeTab
        }

        // Spezifische Filterungen nach Icon-ID sortiert
        switch (hideMenu) {
            case 1: // Long click
                removeItemByIcon(R.drawable.icon_delete, selectedItemsList, adapter);      // menu_delete
                removeItemByIcon(R.drawable.icon_delete_alt, selectedItemsList, adapter);  // menu_delete_entry
                removeItemByIcon(R.drawable.icon_edit, selectedItemsList, adapter);        // menu_edit
                break;
            case 2: // List search
                removeItemByIcon(R.drawable.icon_edit, selectedItemsList, adapter);        // menu_edit
                removeItemByIcon(R.drawable.icon_delete_alt, selectedItemsList, adapter);  // menu_delete_entry
                break;
            case 3: // Bookmark
                removeItemByIcon(R.drawable.icon_delete, selectedItemsList, adapter);      // menu_delete
                removeItemByIcon(R.drawable.icon_bookmark, selectedItemsList, adapter);    // menu_save_bookmark
                break;
            case 4: // History
                removeItemByIcon(R.drawable.icon_delete, selectedItemsList, adapter);      // menu_delete
                removeItemByIcon(R.drawable.icon_edit, selectedItemsList, adapter);        // menu_edit
                break;
        }

        if (mainMenu) configureOverflowNavigation(dialog_overflow, recyclerView, adapter, true);
    }

    private void showDatabaseDeleteSnackbar(View anchorView, View.OnClickListener onConfirm) {
        Snackbar snackbar = Snackbar.make(anchorView, R.string.hint_database, Snackbar.LENGTH_SHORT);
        HelperUtils.makeSnackbarRound(snackbar);
        snackbar.setAction(R.string.app_ok, onConfirm);
        snackbar.show();
    }

    private void setupProfileCheckbox(final CheckBox checkBox, final String suffix, final boolean defaultValue, final String profile, final String url, final FloatingActionButton buttonProfile) {
        final String finalKey = listStandard.isWhite(url) ? profile : NinjaWebView.getProfile();
        checkBox.setChecked(sp.getBoolean(finalKey + suffix, defaultValue));
        checkBox.setOnClickListener(v -> {
            if (!listStandard.isWhite(url) && "profileStandard".equals(NinjaWebView.getProfile())) {
                ninjaWebView.setProfileChanged();
                setProfileIcon(buttonProfile, url);
            }
            final String currentKey = listStandard.isWhite(url) ? profile : NinjaWebView.getProfile();
            sp.edit().putBoolean(currentKey + suffix, checkBox.isChecked()).apply();
        });
    }

    public void showDialogFastToggle(final String title, final String url, final FloatingActionButton floatingActionButton) {
        // 1. Frühzeitiger Abbruch bei ungültiger URL (Null-Safety)
        if (null == url) {
            CatToast.show(context, getString(R.string.app_error), 2);
            return;
        }

        listStandard = new ProfileList(context);
        ninjaWebView = (NinjaWebView) currentAlbumController;
        final String profile = listStandard.isWhite(url) ? HelperUtils.domain(url) : sp.getString("profile", "profileStandard");
        final boolean isWhite = listStandard.isWhite(url);

        // 2. Dialog initialisieren und anzeigen
        final MaterialAlertDialogBuilder builderFastToggle = new MaterialAlertDialogBuilder(context);
        final View dialogView = LayoutInflater.from(builderFastToggle.getContext()).inflate(R.layout.dialog_fast_toggle, null);

        final View scrollDividerTop = dialogView.findViewById(R.id.scrollDividerTop);
        final View scrollDividerBottom = dialogView.findViewById(R.id.scrollDividerBottom);
        final NestedScrollView scrollView = dialogView.findViewById(R.id.scrollView);
        assert null != scrollView;
        assert null != scrollDividerTop;
        assert null != scrollDividerBottom;
        HelperUtils.setupDialogDividers(scrollView, scrollDividerTop, scrollDividerBottom);

        builderFastToggle.setView(dialogView);
        final AlertDialog dialogFastToggle = builderFastToggle.create();dialogFastToggle.setOnDismissListener(dialogInterface -> setProfileIcon(floatingActionButton, url));
        dialogFastToggle.show();

        // 3. UI-Elemente zuweisen & Basis-Sichtbarkeiten
        final FloatingActionButton buttonProfile = dialogView.findViewById(R.id.buttonProfile);
        final Button ib_save = dialogView.findViewById(R.id.ib_save);
        final Button ib_delete = dialogView.findViewById(R.id.ib_delete);
        final ImageView icon_standard = dialogView.findViewById(R.id.icon_standard);
        final RelativeLayout checkbox_reset = dialogView.findViewById(R.id.checkbox_reset);

        // Icons für die Buttons direkt im Code setzen
        ((com.google.android.material.button.MaterialButton) ib_save).setIconResource(R.drawable.icon_menu_save);
        ((com.google.android.material.button.MaterialButton) ib_delete).setIconResource(R.drawable.icon_delete);
        ((com.google.android.material.button.MaterialButton) dialogView.findViewById(R.id.ib_reload)).setIconResource(R.drawable.icon_refresh);
        ((com.google.android.material.button.MaterialButton) dialogView.findViewById(R.id.ib_settings)).setIconResource(R.drawable.icon_settings);
        ((com.google.android.material.button.MaterialButton) dialogView.findViewById(R.id.button_help)).setIconResource(R.drawable.icon_help);
        ((com.google.android.material.button.MaterialButton) dialogView.findViewById(R.id.item_checkBox)).setIconResource(R.drawable.icon_redirect);

        HelperUtils.setupCardView(HelperUtils.getActivity(context), dialogView, title, url, ninjaWebView, null, dialogFastToggle, false);
        Objects.requireNonNull(dialogFastToggle.getWindow()).setGravity(Gravity.BOTTOM);

        ib_save.setVisibility(isWhite ? GONE : VISIBLE);
        ib_delete.setVisibility(isWhite ? VISIBLE : GONE);

        // 4. Standard-Icon-Status ermitteln
        int iconRes = R.drawable.icon_close;
        if (sp.getBoolean("sp_standard_restart", false)) iconRes = R.drawable.icon_restart;
        else if (sp.getBoolean("sp_standard_always", true)) iconRes = R.drawable.icon_check;
        icon_standard.setImageResource(iconRes);

        // 5. Standard-Reset PopupMenü
        checkbox_reset.setOnClickListener(v -> {
            final PopupMenu popupMenu = new PopupMenu(context, checkbox_reset);
            popupMenu.getMenuInflater().inflate(R.menu.menu_standard, popupMenu.getMenu());
            popupMenu.setOnMenuItemClickListener(menuItem -> {
                boolean always = false, restart = false;
                int res = R.drawable.icon_close;

                if (menuItem.getItemId() == R.id.menu_standardAlways) {
                    always = true;
                    res = R.drawable.icon_check;
                } else if (menuItem.getItemId() == R.id.menu_standardRestart) {
                    restart = true;
                    res = R.drawable.icon_restart;
                }

                sp.edit().putBoolean("sp_standard_always", always).putBoolean("sp_standard_restart", restart).apply();
                icon_standard.setImageResource(res);
                return true;
            });
            popupMenu.show();
        });

        // 6. Weiterleitungen & ScreenOn & Links
        dialogView.findViewById(R.id.item_checkBox).setOnClickListener(v ->
                new DialogCustomRedirects().show(getSupportFragmentManager(), "redirect"));

        final CheckBox checkbox_screenOn = dialogView.findViewById(R.id.checkbox_screenOn);
        checkbox_screenOn.setChecked(sp.getBoolean("sp_screenOn", false));
        checkbox_screenOn.setOnClickListener(v -> {
            sp.edit().putBoolean("sp_screenOn", checkbox_screenOn.isChecked()).remove(SCREEN_AWAKE_SECONDS).apply();
            dialogFastToggle.cancel();
            refreshScreenTimeout();
        });

        final CheckBox checkbox_links = dialogView.findViewById(R.id.checkbox_links);
        checkbox_links.setChecked(sp.getBoolean("sp_tabBackground", false));
        checkbox_links.setOnClickListener(v -> sp.edit().putBoolean("sp_tabBackground", checkbox_links.isChecked()).apply());

        final TextView titleViewSettings = dialogView.findViewById(R.id.titleViewSettings);
        titleViewSettings.setText(String.format("%s %s", context.getString(R.string.app_name), context.getString(R.string.setting_label)));

        // 7. Alle Profil-Checkboxen (Zuweisung & Initialisierung via Hilfsmethode)
        final CheckBox checkbox_image = dialogView.findViewById(R.id.checkbox_image);
        final CheckBox checkbox_adBlock = dialogView.findViewById(R.id.checkbox_adBlock);
        final CheckBox checkbox_tracking = dialogView.findViewById(R.id.checkbox_trackingURL);
        final CheckBox checkbox_fingerPrint = dialogView.findViewById(R.id.checkbox_fingerPrint);
        final CheckBox checkbox_cookies = dialogView.findViewById(R.id.checkbox_cookies);
        final CheckBox checkbox_cookiesThirdParty = dialogView.findViewById(R.id.checkbox_cookiesThirdParty);
        final CheckBox checkbox_cookiesBanner = dialogView.findViewById(R.id.checkbox_cookiesBanner);
        final CheckBox checkbox_java = dialogView.findViewById(R.id.checkbox_java);
        final CheckBox checkbox_javaPopUp = dialogView.findViewById(R.id.checkbox_javaPopUp);
        final CheckBox checkbox_history = dialogView.findViewById(R.id.checkbox_history);
        final CheckBox checkbox_camera = dialogView.findViewById(R.id.checkbox_camera);
        final CheckBox checkbox_mic = dialogView.findViewById(R.id.checkbox_mic);
        final CheckBox checkbox_dom = dialogView.findViewById(R.id.checkbox_dom);
        final CheckBox checkbox_nightView = dialogView.findViewById(R.id.checkbox_nightView);
        final CheckBox checkbox_saveData = dialogView.findViewById(R.id.checkbox_saveData);
        final CheckBox checkbox_location = dialogView.findViewById(R.id.checkbox_location);
        final CheckBox checkbox_drm = dialogView.findViewById(R.id.checkbox_drm);

        setupProfileCheckbox(checkbox_image, "_images", false, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_java, "_javascript", false, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_javaPopUp, "_javascriptPopUp", false, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_cookies, "_cookies", true, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_cookiesThirdParty, "_cookiesThirdParty", false, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_location, "_location", false, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_mic, "_microphone", false, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_camera, "_camera", false, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_dom, "_dom", false, profile, url, buttonProfile);

        setupProfileCheckbox(checkbox_cookiesBanner, "_deny_cookie_banners", true, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_fingerPrint, "_fingerPrintProtection", false, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_adBlock, "_adBlock", true, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_tracking, "_tracking", true, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_saveData, "_saveData", true, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_history, "_saveHistory", true, profile, url, buttonProfile);
        setupProfileCheckbox(checkbox_drm, "_drm", true, profile, url, buttonProfile);

        setupProfileCheckbox(checkbox_nightView, "_night", true, profile, url, buttonProfile);

        // 9. Speicher-Button (ib_save)
        ib_save.setOnClickListener(v -> {
            final String domain = HelperUtils.domain(url);
            listStandard.removeDomain(domain);
            listStandard.addDomain(domain);

            sp.edit()
                    .putBoolean(domain + "_saveData", checkbox_saveData.isChecked())
                    .putBoolean(domain + "_images", checkbox_image.isChecked())
                    .putBoolean(domain + "_adBlock", checkbox_adBlock.isChecked())
                    .putBoolean(domain + "_tracking", checkbox_tracking.isChecked())
                    .putBoolean(domain + "_location", checkbox_location.isChecked())
                    .putBoolean(domain + "_fingerPrintProtection", checkbox_fingerPrint.isChecked())
                    .putBoolean(domain + "_cookies", checkbox_cookies.isChecked())
                    .putBoolean(domain + "_cookiesThirdParty", checkbox_cookiesThirdParty.isChecked())
                    .putBoolean(domain + "_deny_cookie_banners", checkbox_cookiesBanner.isChecked())
                    .putBoolean(domain + "_javascript", checkbox_java.isChecked())
                    .putBoolean(domain + "_javascriptPopUp", checkbox_javaPopUp.isChecked())
                    .putBoolean(domain + "_saveHistory", checkbox_history.isChecked())
                    .putBoolean(domain + "_camera", checkbox_camera.isChecked())
                    .putBoolean(domain + "_microphone", checkbox_mic.isChecked())
                    .putBoolean(domain + "_dom", checkbox_dom.isChecked())
                    .putBoolean(domain + "_night", checkbox_nightView.isChecked())
                    .putBoolean(domain + "_drm", checkbox_drm.isChecked())
                    .apply();

            if (sp.getBoolean("sp_standard_always", true)) {
                sp.edit().putString("profile", "profileStandard").apply();
            }
            setProfileIcon(buttonProfile, url);
            dialogFastToggle.cancel();
            ninjaWebView.reload();
        });

        // 10. Löschen-Button (ib_delete)
        ib_delete.setOnClickListener(view -> {
            final String domain = HelperUtils.domain(url);
            listStandard.removeDomain(domain);

            if (sp.getBoolean("sp_standard_always", true)) {
                sp.edit().putString("profile", "profileStandard").apply();
            }
            setProfileIcon(buttonProfile, url);
            dialogFastToggle.cancel();
            ninjaWebView.reload();
        });

        // 11. Systemtasten (Reload, Settings, Help)
        dialogView.findViewById(R.id.ib_reload).setOnClickListener(view -> {
            if (null != ninjaWebView) { dialogFastToggle.cancel();
                ninjaWebView.reload(); }
        });

        dialogView.findViewById(R.id.ib_settings).setOnClickListener(view -> {
            if (null != ninjaWebView) {
                dialogFastToggle.cancel();
                settingsLauncher.launch(new Intent(this, Settings_Activity.class));
            }
        });

        dialogView.findViewById(R.id.button_help).setOnClickListener(view -> {
            dialogFastToggle.cancel();
            BrowserUnit.intentURL(this, Uri.parse("https://codeberg.org/Gaukler_Faun/FOSS_Browser/wiki/Settings-Dialog.-"));
        });

        // 12. Tiramisu Benachrichtigungs-Berechtigung
        if (TIRAMISU <= SDK_INT && sp.getBoolean("sp_tabBackground", false)) {
            if (PackageManager.PERMISSION_GRANTED != checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)) {
                HelperUtils.showCustomMaterialDialogWithTwoActions(
                        context,
                        R.drawable.icon_alert,
                        getString(R.string.dialog_backGround),
                        getString(R.string.app_permission),
                        "",

                        // Mehrzeilige Funktion für den positiven Button (OK)
                        () -> {
                            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1234567);
                            return true; // Schließt den Dialog nach dem Klick
                        },

                        () -> true // Schließt den Dialog einfach
                );
            }
        }
    }
    
    public void setProfileIcon (final FloatingActionButton floatingActionButton, final String url) {

        final String profile = sp.getString("profile", "profileStandard");

        if ("profileStandard".equals(profile)) {
            floatingActionButton.setImageResource(R.drawable.icon_profile_standard);
            fab_menu.setImageResource(R.drawable.icon_profile_standard);
        } else {
            floatingActionButton.setImageResource(R.drawable.icon_profile_changed);
            fab_menu.setImageResource(R.drawable.icon_profile_changed);
        }
        listStandard = new ProfileList(context);
        if (listStandard.isWhite(url)) {
            floatingActionButton.getDrawable().mutate().setTint(HelperUtils.AppColors.colorSecondary);
            fab_menu.getDrawable().mutate().setTint(HelperUtils.AppColors.colorSecondary);
        }
    }

    private void showDialogFilter() {
        final MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context);
        final View dialogView = View.inflate(context, R.layout.dialog_menu, null);
        builder.setTitle(R.string.setting_filter);
        builder.setIcon(R.drawable.icon_filter);
        builder.setView(dialogView);
        builder.setNegativeButton(R.string.app_cancel, (d, w) -> d.cancel());
        final AlertDialog dialog = builder.create();
        dialog.show();
        Objects.requireNonNull(dialog.getWindow()).setGravity(Gravity.BOTTOM);
        RelativeLayout cardView = dialogView.findViewById(R.id.item_CardViewItem);
        cardView.setVisibility(GONE);

        List<MenuItem> gridList = new LinkedList<>();
        HelperUtils.addFilterItems(activity, gridList);

        final AdapterMenu gridAdapter = new AdapterMenu(context, gridList, true, (item, position) -> {
            filter = true;
            filterBy = item.data();
            dialog.cancel();
            bottom_navigation.setSelectedItemId(R.id.page_2);
        });

        HelperUtils.setupRecylerView(context, dialogView, gridAdapter);

    }

    // ==========================================
    // DIALOG: CUSTOM-SUCHE ANZEIGEN & ERSTELLEN
    // ==========================================
    private void showDialogCustomSearches(final String url) {
        search_input.clearFocus();

        if (null != dialogOverview && dialogOverview.isShowing()) {
            dialogOverview.cancel();
        }
        // 1. Haupt-Dialog & View initialisieren
        final MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context);
        final View dialogView = View.inflate(context, R.layout.custom_redirects_list, null);
        final RecyclerView recyclerView = dialogView.findViewById(R.id.redirects_recycler);
        // Konfiguration: Liste startet von unten befüllt und nach unten gescrollt
        final LinearLayoutManager layoutManager = new LinearLayoutManager(context);
        recyclerView.setLayoutManager(layoutManager);
        // 2. Custom-Redirects aus den SharedPreferences laden
        ArrayList<CustomItemsUtils.CustomItem> redirects = new ArrayList<>();
        try {
            redirects = CustomItemsUtils.getSearches(sp);
        } catch (final JSONException e) {
            Log.e("Searches parsing", e.toString());
        }
        final AdapterCustomList adapter = new AdapterCustomList(context, url, redirects, list -> {
            try {
                CustomItemsUtils.saveSearches(list);
            } catch (final org.json.JSONException e) {
                android.util.Log.e("CustomSearches", "Fehler beim Speichern", e);
            }
        });
        recyclerView.setAdapter(adapter);
        // 3. Text in die TextView im Layout setzen (statt builder.setMessage)
        final TextView messageTextView = dialogView.findViewById(R.id.dialog_message_text);
        messageTextView.setText(url);
        final View spacer = dialogView.findViewById(R.id.spacer);
        if (null != spacer) {
            spacer.setVisibility(GONE);
        }
        // 5. Aktion: Neuen Custom-Suchanbieter hinzufügen (Positive Button)
        builder.setPositiveButton(R.string.create_new, (d, w) -> {
            final MaterialAlertDialogBuilder builderAddCustom = new MaterialAlertDialogBuilder(context);
            final View dialogViewAddCustom = View.inflate(context, R.layout.create_new_redirect, null);

            final TextInputEditText source = dialogViewAddCustom.findViewById(R.id.source);
            final TextInputEditText target = dialogViewAddCustom.findViewById(R.id.target);

            final TextInputLayout sourceLayout = dialogViewAddCustom.findViewById(R.id.sourceLayout);
            final TextInputLayout targetLayout = dialogViewAddCustom.findViewById(R.id.targetLayout);
            if (null != sourceLayout) sourceLayout.setHint(getString(R.string.dialog_title_hint));
            if (null != targetLayout) targetLayout.setHint(getString(R.string.dialog_URL_hint));

            builderAddCustom.setTitle(R.string.custom_searches_title);
            builderAddCustom.setIcon(R.drawable.icon_search);
            builderAddCustom.setView(dialogViewAddCustom);
            builderAddCustom.setNegativeButton(R.string.app_cancel, null);

            builderAddCustom.setPositiveButton(R.string.app_ok, (d2, w2) -> {


                final String sourceText = Objects.requireNonNull(source.getText()).toString().trim();
                final String targetText = Objects.requireNonNull(target.getText()).toString().trim();

                if (sourceText.isEmpty() || targetText.isEmpty()) return;
                // Element zum Adapter hinzufügen
                adapter.addRedirect(new CustomItemsUtils.CustomItem(sourceText, targetText));


                adapter.triggerSave();
            });

            final AlertDialog dialogCustomSearchesNew = builderAddCustom.create();
            dialogCustomSearchesNew.show();
            Objects.requireNonNull(dialogCustomSearchesNew.getWindow()).setGravity(Gravity.BOTTOM);
        });
        // 6. Aktion: Abbrechen (Negative Button)
        builder.setNegativeButton(R.string.app_cancel, (d, w) -> {
            if (null != dialogCustomSearches) dialogCustomSearches.cancel();
        });
        // Metadaten für den Hauptdialog festlegen
        builder.setTitle(R.string.custom_searches_title);
        builder.setIcon(R.drawable.icon_search);
        builder.setView(dialogView); // Setzt unser custom XML-Layout
        builder.setCancelable(false);
        // 7. Divider initialisieren (Korrekt aus dialogView ausgelesen)
        final View scrollDividerBottom = dialogView.findViewById(R.id.scrollDividerBottom);
        final View scrollDividerTop = dialogView.findViewById(R.id.scrollDividerTop);
        if (null != scrollDividerBottom && null != scrollDividerTop) {
            HelperUtils.setupDialogDividers(recyclerView, scrollDividerTop, scrollDividerBottom);
        }
        // 8. Haupt-Dialog fertigstellen, einblenden und konfigurieren
        dialogCustomSearches = builder.create();
        dialogCustomSearches.show();
        Objects.requireNonNull(dialogCustomSearches.getWindow()).setGravity(Gravity.BOTTOM);
    }

    private void exitBrowser() {
        closeGlassesKeyboard();
        // Rokid can terminate the process as soon as the task is removed,
        // before onDestroy or an asynchronous preference write can run.
        SharedPreferences.Editor exit = sp.edit().putBoolean("wasClosedCleanly", true).remove(RECOVERY_PENDING);
        if (!sp.getBoolean("sp_reloadTabs", false)) exit.remove("openTabs");
        exit.commit();
        finishAndRemoveTask();
    }

    public void saveOpenedTabs() {
        if (isFinishing()) return;
        // Save during this session so an unexpected process death can be recovered.
        // Whether to restore is decided on the next launch.
        if (!sp.getBoolean("sp_restoreTabs", true) && !shouldKeepTabs()) {
            sp.edit().remove("openTabs").apply();
            return;
        }

        JSONArray jsonArray = new JSONArray();
        for (int i = 0; i < BrowserContainer.size(); i++) {
            if (BrowserContainer.get(i) instanceof NinjaWebView webView) {
                String url = webView.getAlbumUrl();
                if (url == null || url.isEmpty()) continue;

                if (currentAlbumController == webView) {
                    JSONArray updated = new JSONArray();
                    updated.put(url);
                    for (int j = 0; j < jsonArray.length(); j++) {
                        updated.put(jsonArray.optString(j));
                    }
                    jsonArray = updated;
                } else {
                    jsonArray.put(url);
                }
            }
        }
        sp.edit().putString("openTabs", jsonArray.toString()).apply();
    }

    private void setCustomFullscreen(final boolean fullscreen) {
        final Window window = getWindow();
        if (window == null) return;

        WindowCompat.setDecorFitsSystemWindows(window, !fullscreen);
        final WindowInsetsControllerCompat insetsController = WindowCompat.getInsetsController(window, window.getDecorView());

        if (fullscreen) {
            insetsController.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            insetsController.hide(WindowInsetsCompat.Type.systemBars());
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars());
        }
    }

    private void copyLink(final String url) {
        final ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        final ClipData clip = ClipData.newPlainText("text", url);
        Objects.requireNonNull(clipboard).setPrimaryClip(clip);
        CatToast.show(context, getString(R.string.app_done), 1);
    }

    public void shareLink(final String title, final String url) {
        TrackingUtils.shareWithTrackingCheck(ninjaWebView, url, urlToShare -> {
            final Intent sharingIntent = new Intent(Intent.ACTION_SEND);
            sharingIntent.setType("text/plain");
            sharingIntent.putExtra(Intent.EXTRA_SUBJECT, title);
            sharingIntent.putExtra(Intent.EXTRA_TEXT, urlToShare);
            context.startActivity(Intent.createChooser(sharingIntent, context.getString(R.string.menu_share_link)));
        });
    }

    private void postLink(final String data, final Dialog dialogParent) {
        final String urlForPosting = sp.getString("urlForPosting", "");

        if (!urlForPosting.isEmpty()) {
            final ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            final ClipData clip = ClipData.newPlainText("text", data);
            Objects.requireNonNull(clipboard).setPrimaryClip(clip);
            CatToast.show(context, getString(R.string.app_done), 1);
            addAlbum("", urlForPosting, true);
        } else {
            final MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context);
            final View dialogViewSubMenu = View.inflate(context, R.layout.dialog_edit_text, null);
            final TextInputLayout textInputLayout = dialogViewSubMenu.findViewById(R.id.textInputLayout);
            textInputLayout.setHint(activity.getString(R.string.dialog_URL_hint));

            builder.setView(dialogViewSubMenu);
            builder.setTitle(getString(R.string.dialog_postOnWebsite));
            builder.setMessage(getString(R.string.dialog_postOnWebsiteHint));
            builder.setIcon(R.drawable.icon_post);
            builder.setNegativeButton(R.string.app_cancel, null);
            builder.setPositiveButton(R.string.app_ok, ((dialogInterface2, i2) -> {
                final EditText textInput = dialogViewSubMenu.findViewById(R.id.textInput);
                final String shareTop = textInput.getText().toString().trim();
                sp.edit().putString("urlForPosting", shareTop).apply();
                final ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                final ClipData clip = ClipData.newPlainText("text", data);
                Objects.requireNonNull(clipboard).setPrimaryClip(clip);
                CatToast.show(context, getString(R.string.app_done), 1);
                addAlbum("", shareTop, true);
                try {
                    dialogParent.cancel();
                } catch (final Exception e) {
                    Log.i(TAG, "shouldOverrideUrlLoading Exception:" + e);
                }
            }));

            final AlertDialog dialog = builder.create();
            dialog.show();
            Objects.requireNonNull(dialog.getWindow()).setGravity(Gravity.BOTTOM);
            useGlassesDialogKeyboard(dialog, dialogViewSubMenu.findViewById(R.id.textInput));
        }
    }
    private void searchOnSite() {
        appBar.setVisibility(GONE);
        searchOnSiteLayout.setVisibility(VISIBLE);
        selectBrowserTarget(BrowserTarget.SCROLL);
        ((TextInputLayout) findViewById(R.id.searchOnSite_textField)).setHint(R.string.menu_other_searchSite);
        searchOnSiteInput.setShowSoftInputOnFocus(false);
        searchOnSiteInput.requestFocus();
        searchOnSiteInput.post(() -> openNativeGlassesEditor(searchOnSiteInput, () -> {
            searchOnSiteInput.clearFocus();
            ((TextInputLayout) findViewById(R.id.searchOnSite_textField)).setHint(R.string.rokid_find_hint);
        }));
    }
    private void saveBookmark(final String title, final String url) {
        final RecordAction action = new RecordAction(context);
        action.open(true);
        if (action.checkUrl(url, RecordUnit.TABLE_BOOKMARK))
            CatToast.show(context, R.string.rokid_already_saved, 1);
        else {
            action.addBookmark(new Record(title, url, 0, 0));
            CatToast.show(context, getString(R.string.app_done), 1);
        }
        action.close();
    }

    private void performGesture(final String gesture, final String url) {
        final String gestureAction = Objects.requireNonNull(sp.getString(gesture, "0"));
        switch (gestureAction) {
            case "01":
                break;
            case "02":
                if (ninjaWebView.canGoForward()) {
                    ninjaWebView.stopLoading();
                    final WebBackForwardList mWebBackForwardList = ninjaWebView.copyBackForwardList();
                    final String historyUrl = mWebBackForwardList.getItemAtIndex(mWebBackForwardList.getCurrentIndex() + 1).getUrl();
                    ninjaWebView.initPreferences(historyUrl);
                    ninjaWebView.goForward();
                }
                else CatToast.show(context, R.string.toast_webview_forward, 2);
                break;
            case "03":
                goToPreviousPage();
                break;
            case "04":
                ninjaWebView.pageUp(true);
                break;
            case "05":
                ninjaWebView.pageDown(true);
                break;
            case "06":
                showAlbum(nextAlbumController(false));
                break;
            case "07":
                showAlbum(nextAlbumController(true));
                break;
            case "08":
                new Handler(Looper.getMainLooper()).postDelayed(this::showOverview, 100);
                break;
            case "09":
                addAlbum(getString(R.string.app_name), Objects.requireNonNull(sp.getString("favoriteURL", "https://codeberg.org/Gaukler_Faun/FOSS_Browser/wiki")), true);
                break;
            case "10":
                removeAlbum(currentAlbumController);
                break;
            case "11":
                overViewTab = getString(R.string.album_title_tab);
                setSelectedTab();
                new Handler(Looper.getMainLooper()).postDelayed(this::showOverview, 100);
                break;
            case "12":
                shareLink(ninjaWebView.getTitle(), Objects.requireNonNull(ninjaWebView.getUrl()));
                break;
            case "13":
                searchOnSite();
                break;
            case "14":
                saveBookmark(ninjaWebView.getTitle(), url);
                break;
            case "16":
                ninjaWebView.reload();
                break;
            case "17":
                ninjaWebView.loadUrl(Objects.requireNonNull(sp.getString("favoriteURL", "https://codeberg.org/Gaukler_Faun/FOSS_Browser/wiki")));
                break;
            case "18":
                bottom_navigation.setSelectedItemId(R.id.page_2);
                showDialogFilter();
                break;
            case "19":
                showDialogFastToggle(ninjaWebView.getTitle(), ninjaWebView.getUrl(), fab_menu);
                break;
            case "22":
                sp.edit().putBoolean("sp_screenOn", !sp.getBoolean("sp_screenOn", false))
                        .remove(SCREEN_AWAKE_SECONDS).apply();
                triggerRebirth(context);
                break;
            case "24":
                copyLink(ninjaWebView.getUrl());
                break;
            case "25":
                final Intent settings = new Intent(context, Settings_Activity.class);
                settingsLauncher.launch(settings);
                break;
            case "26":
                exitBrowser();
                break;
            case "27":
                sp.edit().putString("profile", "profileStandard").apply();
                ninjaWebView.reload();
                break;
            case "29":
                startActivity(Intent.createChooser(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS), null));
                break;
            case "30":
                overViewTab = getString(R.string.album_title_bookmarks);
                setSelectedTab();
                new Handler(Looper.getMainLooper()).postDelayed(this::showOverview, 100);
                break;
            case "31":
                overViewTab = getString(R.string.album_title_history);
                setSelectedTab();
                new Handler(Looper.getMainLooper()).postDelayed(this::showOverview, 100);
                break;
            case "32":
                DialogWebsiteInfo.show(activity, ninjaWebView, null, ninjaWebView.getTitle(), url);
                break;
        }
    }

    private void closeTabConfirmation(Runnable okAction) {
        if (!sp.getBoolean("sp_close_tab_confirm", false)) okAction.run();
        else confirmMenuAction(R.string.toast_quit_TAB, R.string.menu_closeTab, R.drawable.icon_tab_remove, okAction);
    }

    private void confirmMenuAction(int title, int confirmLabel, int icon, Runnable action) {
        showChoices(getString(title), List.of(
                new MenuItemOverflow(getString(R.string.app_cancel), android.R.drawable.ic_menu_close_clear_cancel, () -> {}),
                new MenuItemOverflow(getString(confirmLabel), icon, action)), 0);
    }

    private void confirmRestart() {
        confirmMenuAction(R.string.toast_restart, R.string.menu_restart, R.drawable.icon_restart, () -> {
            sp.edit().putInt("restart_changed", 0).putBoolean("restoreOnRestart", true).apply();
            saveOpenedTabs();
            recreate();
        });
    }
    private File copyHtmlToCache(final Context context, final Uri uri) {
        try {
            final InputStream inputStream = context.getContentResolver().openInputStream(uri);
            if (null == inputStream) return null;
            final File cacheFile = new File(context.getCacheDir(), "temp_preview.html");
            final FileOutputStream outputStream = new FileOutputStream(cacheFile);
            final byte[] buffer = new byte[4096];
            int bytesRead;
            while (-1 != (bytesRead = inputStream.read(buffer))) {
                outputStream.write(buffer, 0, bytesRead);
            }
            inputStream.close();
            outputStream.close();
            return cacheFile;
        } catch (final Exception e) {
            final String text = context.getString(R.string.app_error) + ": " + e;
            CatToast.show(context, text, 2);
            return null;
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void dispatchIntent(final Intent intent) {
        final String action = intent.getAction();
        String url = intent.getStringExtra(Intent.EXTRA_TEXT);
        final Uri dataUri = intent.getData();
        final String mimeType = intent.getType();
        getIntent().setAction("");
        if ("".equals(action)) {
            Log.i(TAG, "resumed FOSS browser");
        } else if (Intent.ACTION_MAIN.equals(action)) {
            openGoogleHome();
            return;
        } else if (null != filePathCallback) {
            filePathCallback = null;
        } else if (Intent.ACTION_VIEW.equals(action) && null != dataUri
                && ("https".equalsIgnoreCase(dataUri.getScheme()) || "http".equalsIgnoreCase(dataUri.getScheme()))) {
            selectBrowserTarget(BrowserTarget.SCROLL);
            addAlbum(null, dataUri.toString(), true);
        } else if (Intent.ACTION_VIEW.equals(action) && null != dataUri) {
            String fileName = null;
            if ("content".equals(dataUri.getScheme())) {
                try (final Cursor cursor = getContentResolver().query(dataUri, null, null, null, null)) {
                    if (null != cursor && cursor.moveToFirst()) {
                        final int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        if (-1 != nameIndex) {
                            fileName = cursor.getString(nameIndex);
                        }
                    }
                } catch (final Exception e) {
                    CatToast.show(context, getString(R.string.app_error), 2);
                }
            } else if ("file".equals(dataUri.getScheme())) {
                fileName = dataUri.getLastPathSegment();
            }
            if (null == fileName) {
                fileName = "Unbekannte_Datei.txt";
            }

            String extension = "";
            final int lastDot = fileName.lastIndexOf('.');
            if (0 <= lastDot) {
                extension = fileName.substring(lastDot + 1).toLowerCase();
            }

            final List<String> allowedExtensions = Arrays.asList(
                    "html", "txt", "xml", "json", "java", "md", "js", "css", "sh", "py", "org", "gpx"
            );

            if (!allowedExtensions.contains(extension)) {
                CatToast.show(context, getString(R.string.dialog_supported), 2);
                return;
            }
            // 3. Fehlerfreie Pfad-Generierung für content:// und file://
            final String filePath = dataUri.getPath();
            final String displayPath = null != filePath ? filePath : dataUri.toString();
            // Korrektur: Wenn die URI bereits eine Content-URI ist, belassen wir sie so, statt "file://" davorzuklatschen
            final String virtualFileUrl = "file".equals(dataUri.getScheme()) && null != filePath ? "file://" + filePath : dataUri.toString();
            final String fileContent = readTextFromUri(this, dataUri);

            if (!fileContent.trim().isEmpty()) {
                if ("html".equals(extension) || (null != mimeType && mimeType.contains("html"))) {
                    final File localHtmlFile = copyHtmlToCache(this, dataUri);
                    if (null != localHtmlFile && localHtmlFile.exists()) {
                        addAlbum(fileName, "file://" + localHtmlFile.getAbsolutePath(), true);
                        ninjaWebView.loadUrl("file://" + localHtmlFile.getAbsolutePath());
                    } else {
                        addAlbum(fileName, "about:blank" , true);
                        ninjaWebView.loadDataWithBaseURL(null, fileContent, "text/html", "UTF-8", null);
                    }
                } else {
                    // UNIVERSAL-METHODE für XML, JSON, TXT, JAVA, MD, etc.
                    String langClass = "language-txt";
                    String formattedContent = fileContent;
                    // NEU: Inhalts- und Endungserkennung basierend auf der extrahierten Extension
                    if ("xml".equals(extension) || fileContent.trim().startsWith("<")) {
                        langClass = "language-xml";
                    } else if ("json".equals(extension) || fileContent.trim().startsWith("{") || fileContent.trim().startsWith("[")) {
                        langClass = "language-json";
                        try {
                            if (fileContent.trim().startsWith("{")) {
                                final org.json.JSONObject jsonObject = new org.json.JSONObject(fileContent);
                                formattedContent = jsonObject.toString(2);
                            } else if (fileContent.trim().startsWith("[")) {
                                final org.json.JSONArray jsonArray = new org.json.JSONArray(fileContent);
                                formattedContent = jsonArray.toString(2);
                            }
                        } catch (final Exception ignored) {
                            CatToast.show(context, getString(R.string.app_error), 2);
                        }
                    } else if ("java".equals(extension)) {
                        langClass = "language-java";
                    } else if ("md".equals(extension)) {
                        langClass = "language-markdown";
                    } else if ("js".equals(extension)) {
                        langClass = "language-javascript";
                    } else if ("css".equals(extension)) {
                        langClass = "language-css";
                    } else if ("sh".equals(extension)) {
                        langClass = "language-bash";
                    } else if ("py".equals(extension)) {
                        langClass = "language-python";
                    }
                    // HTML-Sonderzeichen maskieren
                    final String escapedContent = formattedContent.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
                    final String htmlWrapper = "<html><head>"
                            + "<meta name='viewport' content='width=device-width, initial-scale=1.0'>"
                            + "<title>" + TextUtils.htmlEncode(fileName) + "</title>"
                            + "<style>"
                            + "  body { margin: 0; padding: 15px; background: #fafafa; font-family: sans-serif; color: #333; }"
                            + "  .file-info { background: #eaeaea; padding: 10px; border-radius: 5px; font-size: 12px; margin-bottom: 15px; border-left: 4px solid #007bb6; word-break: break-all; }"
                            + "  .file-info b { color: #111; }"
                            + "  pre, code { font-family: monospace !important; font-size: 13px !important; white-space: pre-wrap !important; word-wrap: break-word !important; }"
                            + "</style></head><body>"
                            + "<div class='file-info'>"
                            + "  <b>File</b> " + TextUtils.htmlEncode(fileName) + "<br/>"
                            + "  <b>Path</b> " + TextUtils.htmlEncode(displayPath)
                            + "</div>"
                            + "<pre class='" + langClass + "'><code class='" + langClass + "'>"
                            + escapedContent
                            + "</code></pre>"
                            + "</body></html>";

                    // Only render the escaped preview. Loading the content URI first can
                    // race the generated document or trigger a second download.
                    addAlbum(fileName, "about:blank", true);
                    ninjaWebView.getSettings().setDefaultTextEncodingName("utf-8");
                    ninjaWebView.loadDataWithBaseURL(virtualFileUrl, htmlWrapper, "text/html", "UTF-8", null);
                }
            } else {
                getIntent().setAction("");
                CatToast.show(this, R.string.rokid_no_file_viewer, 1);
            }
        } else if ("postLink".equals(action)) {
            if (1 > BrowserContainer.size()) {
                addAlbum(getString(R.string.app_name), sp.getString("favoriteURL", "https://codeberg.org/Gaukler_Faun/FOSS_Browser/wiki"), true);
            }
            postLink(url, null);
        } else if ("customSearches".equals(action)) {
            if (1 > BrowserContainer.size()) {
                addAlbum(getString(R.string.app_name), sp.getString("favoriteURL", "https://codeberg.org/Gaukler_Faun/FOSS_Browser/wiki"), true);
            }
            showDialogCustomSearches(url);
        } else if (null != intent.getAction() && intent.getAction().equals(Intent.ACTION_PROCESS_TEXT)) {
            final CharSequence text = getIntent().getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
            assert null != text;
            url = text.toString();
            addAlbum(null, url, true);
        } else if (null != intent.getAction() && intent.getAction().equals(Intent.ACTION_WEB_SEARCH)) {
            url = Objects.requireNonNull(intent.getStringExtra(SearchManager.QUERY));
            addAlbum(null, url, true);
        } else if (null != url && Intent.ACTION_SEND.equals(action)) {
            addAlbum(null, url, true);
        } else if (1 > BrowserContainer.size()) {
            addAlbum(getString(R.string.app_name), sp.getString("favoriteURL", "about:blank"), true);
        }
    }

    private void openGoogleHome() {
        if (dialog_overflow != null) dialog_overflow.dismiss();
        if (voiceSearchDialog != null) voiceSearchDialog.dismiss();
        hideSearch();
        hideOverview();
        closeGlassesKeyboard();
        selectBrowserTarget(BrowserTarget.ADDRESS);
        searchOnSiteLayout.setVisibility(GONE);
        appBar.setVisibility(VISIBLE);
        appBar.setTranslationY(0f);
        appBar_buttons.setTranslationY(0f);
        for (AlbumController album : BrowserContainer.list()) {
            if (album instanceof NinjaWebView web && (isGoogleHome(web.getUrl()) || isGoogleHome(web.getAlbumUrl()))) {
                if (album != currentAlbumController) showAlbum(album);
                return;
            }
        }
        addAlbum(getString(R.string.rokid_google_host), GOOGLE_HOME, true);
    }

    private static boolean isGoogleHome(String url) {
        if (url == null) return false;
        final Uri uri = Uri.parse(url);
        return "https".equalsIgnoreCase(uri.getScheme()) && isGoogleHost(uri.getHost())
                && ("/".equals(uri.getPath()) || TextUtils.isEmpty(uri.getPath()));
    }

    private static boolean isGoogleHost(String host) {
        return "www.google.com".equalsIgnoreCase(host) || "google.com".equalsIgnoreCase(host);
    }

    private static String googleQueryFromUrl(String url) {
        if (url == null) return "";
        final Uri uri = Uri.parse(url);
        if (!isGoogleHost(uri.getHost()) || !"/search".equals(uri.getPath())) return "";
        final String query = uri.getQueryParameter("q");
        return query == null ? "" : query;
    }

    private String readTextFromUri(final Context context, final Uri uri) {
        final StringBuilder stringBuilder = new StringBuilder();
        try {
            final InputStream inputStream = context.getContentResolver().openInputStream(uri);
            if (null != inputStream) {
                final BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream));
                String line;
                while (null != (line = reader.readLine())) {
                    stringBuilder.append(line).append("\n");
                }
                inputStream.close();
            }
        } catch (final Exception ignored) {}
        return stringBuilder.toString();
    }

    public void replaceLostTab(NinjaWebView lost) {
        int index = BrowserContainer.indexOf(lost);
        if (index < 0 || isFinishing() || isDestroyed()) return;
        boolean visible = currentAlbumController == lost;
        String url = lost.getAlbumUrl();
        String title = lost.getAlbumTitle();
        if (visible) {
            closeGlassesKeyboard();
            currentAlbumController = null;
            ninjaWebView = null;
        }
        detachFromParent(lost);
        NinjaWebView replacement = createTab(title, TextUtils.isEmpty(url) ? GOOGLE_HOME : url);
        replacement.setPredecessor(lost.getPredecessor());
        replacement.markForReload();
        BrowserContainer.replace(index, replacement);
        lost.disposeLostRenderer();
        if (adapterTabRecycling != null) adapterTabRecycling.notifyItemChanged(index);
        // Wait for a deliberate tap instead of repeatedly starting a failing renderer.
        if (visible) showAlbum(replacement);
    }

    private NinjaWebView createTab(final String title, String url) {

        final NinjaWebView newWebView = new NinjaWebView(context);

        // Long press on a page image or link.
        newWebView.setOnLongClickListener(v -> {
            final WebView.HitTestResult result = newWebView.getHitTestResult();
            final int type = result.getType();
            final String urlResult = result.getExtra();

            if (WebView.HitTestResult.IMAGE_TYPE == type) {
                final String imageURL = result.getExtra();
                final String script = "javascript:(function() {" +
                        "var allImgs = document.getElementsByTagName('img');" +
                        "var targetImg = null;" +
                        "var searchUrl = '" + imageURL + "';" +
                        "for (var i = 0; i < allImgs.length; i++) {" +
                        "   if (allImgs[i].src === searchUrl || searchUrl.endsWith(allImgs[i].getAttribute('src'))) {" +
                        "       targetImg = allImgs[i];" +
                        "       break;" +
                        "   }" +
                        "}" +
                        "if (!targetImg) return 'ERR_NOT_FOUND';" +
                        "if (!targetImg.hasAttribute('alt')) return 'ERR_NO_ALT_ATTR';" +
                        "if (targetImg.alt.trim() === '') return 'ERR_ALT_EMPTY';" +
                        "return targetImg.alt;" +
                        "})()";

                newWebView.evaluateJavascript(script, value -> {
                    if (null != value) {
                        value = value.replaceAll("^\"|\"$", "").trim();
                        value = value.replace("\\\"", "\"");
                        value = value.replace("\\n", "\n").replace("\\r", "\r");
                    }
                    String finalValue = value;

                    runOnUiThread(() -> {
                        final String textToShow;
                        assert null != finalValue;
                        textToShow = switch (finalValue) {
                            case "", "null", "ERR_NOT_FOUND" -> context.getString(R.string.app_error) + ": ERR_ALT_NOT_FOUND";
                            case "ERR_NO_ALT_ATTR" -> context.getString(R.string.app_error) + ": ERR_NO_ALT_ATTR";
                            case "ERR_ALT_EMPTY" -> context.getString(R.string.app_error) + ": ERR_ALT_EMPTY";
                            default -> finalValue.replace("\n", " ").replace("\r", " ");
                        };
                        DialogWebsiteInfo.show(activity, newWebView, textToShow, HelperUtils.domain(urlResult), urlResult);
                    });
                });
                return true;
            }
            if (WebView.HitTestResult.SRC_ANCHOR_TYPE == type || WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE == type) {
                showOverflow(null, 1, HelperUtils.domain(urlResult), urlResult, null, null, 0);
                return true;
            }
            return false;
        });

        // 3. Menü und Erststart-Einstellungen
        MenuHelper.loadMenuList(this);

        if ("no".equals(Objects.requireNonNull(sp.getString("saved_key_ok", "no")))) {
            sp.edit().putString("saved_key_ok", "yes")
                    .putString("setting_gesture_tb_up", "04")
                    .putString("setting_gesture_tb_down", "05")
                    .putString("setting_gesture_tb_left", "03")
                    .putString("setting_gesture_tb_right", "02")
                    .putString("setting_gesture_nav_up", "16")
                    .putString("setting_gesture_nav_down", "10")
                    .putString("setting_gesture_nav_left", "07")
                    .putString("setting_gesture_nav_right", "06")
                    .putString("setting_gesture_tabButton", "19")
                    .putString("setting_gesture_overViewButton", "18")
                    .putBoolean("sp_autofill", true)
                    .apply();
            newWebView.addDefaultBookmark();

        }

        // 4. Controller & Adapter verknüpfen, bevor geladen wird
        newWebView.setBrowserController(this);
        if (adapterTabRecycling != null) {
            newWebView.setAdapterTabRecycling(adapterTabRecycling);
        }
        newWebView.setAlbumTitle(title, url);
        return newWebView;
    }

    private void setWebView(final String title, String url, boolean foreground) {
        NinjaWebView newWebView = createTab(title, url);
        if (url.isEmpty()) newWebView.loadUrl("about:blank");
        else newWebView.loadUrl(url);

        // 5. Tab in den BrowserContainer und die RecyclerView einreihen
        int insertIndex;
        if (null != currentAlbumController) {
            newWebView.setPredecessor(currentAlbumController);
            insertIndex = BrowserContainer.indexOf(currentAlbumController) + 1;
            BrowserContainer.add(newWebView, insertIndex);
        } else {
            BrowserContainer.add(newWebView);
            insertIndex = BrowserContainer.size() - 1;
        }

        if (adapterTabRecycling != null && insertIndex != -1) {
            adapterTabRecycling.notifyItemInserted(insertIndex);
        }

        // 6. Vordergrund vs. Hintergrund behandeln
        if (!foreground) {
            newWebView.deactivate();
            updateTabBadges();
        }  else {
            for (Dialog d : new Dialog[]{dialog_overflow, dialogSearch, dialogCustomSearches, dialogOverview}) {
                if (d != null && d.isShowing()) d.cancel();
            }
            showAlbum(newWebView);
        }
    }

    private synchronized void addAlbum(final String title, String url, boolean foreground) {
        setWebView(title, url, foreground);
    }

    private void triggerRebirth(final Context context) {
        sp.edit().putInt("restart_changed", 0).apply();
        sp.edit().putBoolean("restoreOnRestart", true).apply();
        final Snackbar snackbar = Snackbar.make(ninjaWebView, R.string.toast_restart, Snackbar.LENGTH_SHORT);
        HelperUtils.makeSnackbarRound(snackbar);
        snackbar.setAction(context.getString(R.string.app_ok), (v -> {
            final PackageManager packageManager = context.getPackageManager();
            final Intent intent = packageManager.getLaunchIntentForPackage(context.getPackageName());
            assert null != intent;
            final ComponentName componentName = intent.getComponent();
            final Intent mainIntent = Intent.makeRestartActivityTask(componentName);
            context.startActivity(mainIntent);
            System.exit(0);
        }));
        snackbar.show();
    }
}
