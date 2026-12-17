/*
    This file is part of the browser WebApp.

    browser WebApp is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    browser WebApp is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with the browser webview app.

    If not, see <http://gnu.org>.
 */

package de.baumann.browser.unit;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.text.style.ForegroundColorSpan;
import android.text.style.TypefaceSpan;
import android.text.util.Linkify;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.AttrRes;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.baumann.browser.R;
import de.baumann.browser.activity.BrowserActivity;
import de.baumann.browser.browser.BrowserController;
import de.baumann.browser.browser.ProfileList;
import de.baumann.browser.database.FaviconHelper;
import de.baumann.browser.view.AdapterSearch;
import de.baumann.browser.view.CatToast;
import de.baumann.browser.view.DialogWebsiteInfo;
import de.baumann.browser.view.MenuItem;
import de.baumann.browser.view.NinjaWebView;

public class HelperUtils {

    private static SharedPreferences sp;

    private static final Pattern DOMAIN_PATTERN = Pattern.compile("^(?:www\\.)?([a-zA-Z0-9.-]+\\.[a-zA-Z]{2,12})$");

    private static final int[] FILTER_COLORS = {
            R.color.red, R.color.pink, R.color.purple, R.color.blue,
            R.color.teal, R.color.green, R.color.lime, R.color.yellow,
            R.color.orange, R.color.brown, R.color.grey
    };

    private static final int[] FILTER_NAMES = {
            R.string.color_red, R.string.color_pink, R.string.color_purple, R.string.color_blue,
            R.string.color_teal, R.string.color_green, R.string.color_lime, R.string.color_yellow,
            R.string.color_orange, R.string.color_brown, R.string.color_grey
    };

    private static SharedPreferences getSp(Context context) {
        if (sp == null && context != null) {
            sp = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
        }
        return sp;
    }

    public static Activity getActivity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity activity) return activity;
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    public static void initTheme(Activity context) {
        if (context == null) return;
        SharedPreferences prefs = getSp(context);
        if (prefs.getBoolean("useDynamicColor", false)) {
            switch (Objects.requireNonNull(prefs.getString("sp_theme", "1"))) {
                case "2" -> context.setTheme(R.style.AppTheme_wallpaper_day);
                case "3" -> context.setTheme(R.style.AppTheme_wallpaper_night);
                default -> context.setTheme(R.style.AppTheme_wallpaper);
            }
        } else {
            context.setTheme(R.style.AppTheme);
        }
    }

    public static String domain(String url) {
        if (url == null) return "";
        String trimmed = url.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) return "";

        Matcher matcher = DOMAIN_PATTERN.matcher(trimmed);
        if (matcher.matches()) return matcher.group(1);

        if (!trimmed.contains("://") && !trimmed.startsWith("//")) {
            trimmed = "https://" + trimmed;
        }
        try {
            String host = Uri.parse(trimmed).getHost();
            return host != null ? host.replace("www.", "").trim() : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean createShortcut(Context context, String title, String url) {
        if (context == null || TextUtils.isEmpty(url)) return false;

        ShortcutManager shortcutManager = context.getSystemService(ShortcutManager.class);
        if (shortcutManager == null || !shortcutManager.isRequestPinShortcutSupported()) return false;

        Icon icon = null;
        try (FaviconHelper faviconHelper = new FaviconHelper(context)) {
            Bitmap favicon = faviconHelper.getFavicon(url);
            if (favicon != null && !favicon.isRecycled()) {
                icon = Icon.createWithBitmap(favicon);
            }
        } catch (Exception e) {
            Log.e("FOSS Browser", "Shortcut-Icon Fehler: " + e.getMessage());
        }

        if (icon == null) {
            int appIconResId = context.getApplicationInfo().icon;
            icon = Icon.createWithResource(context, appIconResId != 0 ? appIconResId : android.R.drawable.sym_def_app_icon);
        }

        Intent shortcutIntent = new Intent(context, BrowserActivity.class)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse(url));
        String label = TextUtils.isEmpty(title) ? url : title;
        ShortcutInfo pinShortcutInfo = new ShortcutInfo.Builder(context, url)
                .setShortLabel(label)
                .setLongLabel(label)
                .setIcon(icon)
                .setIntent(shortcutIntent)
                .build();

        return shortcutManager.requestPinShortcut(pinShortcutInfo, null);
    }

    public static void setHighlightedText(@NonNull TextView tv, @NonNull String textToHighlight, boolean showContextSnippet) {
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        if (textToHighlight.isEmpty()) return;

        String text = tv.getText().toString();
        String lowerSearch = textToHighlight.toLowerCase(Locale.ROOT);
        int index = text.toLowerCase(Locale.ROOT).indexOf(lowerSearch);
        if (index == -1) return;

        if (showContextSnippet) {
            int start = Math.max(0, index - 15);
            int end = Math.min(text.length(), index + lowerSearch.length() + 15);
            text = (start > 0 ? "…" : "") + text.substring(start, end) + (end < text.length() ? "…" : "");
            index = index - start + (start > 0 ? 1 : 0);
        }
        SpannableString spannable = buildHighlightedSpannable(text, lowerSearch, index, AppColors.colorSecondary, tv.getTypeface());
        tv.setText(spannable, TextView.BufferType.SPANNABLE);
    }

    private static SpannableString buildHighlightedSpannable(@NonNull String text, @NonNull String lowerSearch, int firstIndex, int color, @Nullable Typeface currentTf) {
        SpannableString spannable = new SpannableString(text);
        String lowerText = text.toLowerCase(Locale.ROOT);
        int len = lowerSearch.length();

        Typeface boldTf = Typeface.create(currentTf, 700, false);

        int index = firstIndex;
        while (index != -1) {
            spannable.setSpan(new ForegroundColorSpan(color), index, index + len, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            Object boldSpan = new TypefaceSpan(boldTf);
            spannable.setSpan(boldSpan, index, index + len, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            index = lowerText.indexOf(lowerSearch, index + len);
        }
        return spannable;
    }

    public static void addFilterItems(Activity activity, List<MenuItem> itemList) {
        if (activity == null || itemList == null) return;
        SharedPreferences prefs = getSp(activity);

        for (int i = 0; i < FILTER_COLORS.length; i++) {
            String suffix = String.format(Locale.US, "%02d", i + 1);
            if (prefs.getBoolean("filter_" + suffix, true)) {
                String defaultName = activity.getString(FILTER_NAMES[i]);
                itemList.add(new MenuItem(prefs.getString("icon_" + suffix, defaultName), 11 - i));
            }
        }
    }

    public static void setFilterIcons(Context context, MaterialCardView ib_icon, long newIcon) {
        if (context == null || ib_icon == null) return;
        int iconIndex = (int) (newIcon & 15);
        ib_icon.setTag(iconIndex);

        int rawColor = (iconIndex >= 1 && iconIndex <= FILTER_COLORS.length)
                ? ContextCompat.getColor(context, FILTER_COLORS[FILTER_COLORS.length - iconIndex])
                : AppColors.colorSurfaceContainerHighest;

        ib_icon.setCardBackgroundColor(MaterialColors.harmonizeWithPrimary(context, rawColor));
    }

    public static void showSoftKeyboard(EditText editText) {
        if (editText == null) return;
        editText.requestFocus();
        editText.postDelayed(() -> {
            Context context = editText.getContext();
            if (context instanceof Activity activity) {
                WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView())
                        .show(WindowInsetsCompat.Type.ime());
            } else {
                InputMethodManager imm = context.getSystemService(InputMethodManager.class);
                if (imm != null) imm.showSoftInput(editText, 0);
            }
            editText.selectAll();
        }, 200);
    }

    public static void setHighlightedText(@NonNull Context context, @NonNull TextView tv, @NonNull String textToHighlight, @Nullable String url) {
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);

        if (textToHighlight.isEmpty()) return;

        String text = tv.getText().toString();
        String lowerText = text.toLowerCase(Locale.ROOT);
        String lowerSearch = textToHighlight.toLowerCase(Locale.ROOT);
        int len = lowerSearch.length();

        int index = lowerText.indexOf(lowerSearch);
        if (index == -1) return;

        boolean isWhite = false;
        if (url != null) {
            try {
                isWhite = new ProfileList(context).isWhite(url);
            } catch (Exception e) {
                android.util.Log.e("HelperUtils", "Error loading lists: " + e);
            }
        }

        int color = (url == null || isWhite)
                ? AppColors.colorSecondary
                : resolveThemeColor(context, com.google.android.material.R.attr.colorOutline);

        SpannableString wordToSpan = new SpannableString(text);

        while (index != -1) {
            int end = index + len;
            wordToSpan.setSpan(new ForegroundColorSpan(color), index, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            wordToSpan.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), index, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            index = lowerText.indexOf(lowerSearch, end);
        }

        // Workaround für Androids StyleSpan-Ellipsize-Bug:
        int availableWidth = tv.getWidth() - tv.getPaddingLeft() - tv.getPaddingRight();
        if (availableWidth > 0) {
            CharSequence ellipsized = TextUtils.ellipsize(wordToSpan, tv.getPaint(), availableWidth, TextUtils.TruncateAt.END);
            tv.setText(ellipsized, TextView.BufferType.SPANNABLE);
        } else {
            // Falls die View beim allerersten Aufruf noch Breite 0 hat, kurz nach dem Layouting ausführen
            tv.setText(wordToSpan, TextView.BufferType.SPANNABLE);
            tv.post(() -> {
                int w = tv.getWidth() - tv.getPaddingLeft() - tv.getPaddingRight();
                if (w > 0) {
                    tv.setText(TextUtils.ellipsize(wordToSpan, tv.getPaint(), w, TextUtils.TruncateAt.END), TextView.BufferType.SPANNABLE);
                }
            });
        }
    }

    private static int resolveThemeColor(Context context, int attributeResId) {
        TypedValue typedValue = new TypedValue();
        context.getTheme().resolveAttribute(attributeResId, typedValue, true);
        return typedValue.data;
    }

    public static void showCustomMaterialDialogWithTwoActions(
            Context context, int dialogIconResId, String title, String text, String link,
            BooleanSupplier positiveActionListener, BooleanSupplier negativeActionListener) {

        StringBuilder msg = new StringBuilder();
        if (!TextUtils.isEmpty(text)) msg.append(text);
        if (!TextUtils.isEmpty(link)) {
            if (!TextUtils.isEmpty(msg)) msg.append("\n\n");
            msg.append(link);
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setMessage(msg.toString())
                .setCancelable(true);

        if (dialogIconResId != 0) builder.setIcon(dialogIconResId);
        if (positiveActionListener != null) {
            builder.setPositiveButton(android.R.string.ok, (d, w) -> { if (positiveActionListener.getAsBoolean()) d.dismiss(); });
        }
        if (negativeActionListener != null) {
            builder.setNegativeButton(android.R.string.cancel, (d, w) -> { if (negativeActionListener.getAsBoolean()) d.dismiss(); });
        }

        AlertDialog dialog = builder.show();
        Objects.requireNonNull(dialog.getWindow()).setGravity(Gravity.BOTTOM);

        TextView messageTv = dialog.findViewById(android.R.id.message);
        if (messageTv != null) {
            Linkify.addLinks(messageTv, Linkify.WEB_URLS | Linkify.EMAIL_ADDRESSES);
            messageTv.setMovementMethod(LinkMovementMethod.getInstance());
        }
    }

    public static void makeSnackbarRound(Snackbar snackbar) {
        View view = snackbar.getView();
        TextView tv = view.findViewById(com.google.android.material.R.id.snackbar_text);
        if (tv != null) tv.setMaxLines(30);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(60f);
        bg.setColor(view.getBackground() instanceof ColorDrawable cd ? cd.getColor() : Color.parseColor("#323232"));

        view.setBackground(bg);
        snackbar.setTextMaxLines(100);
    }

    public static void setupCardView(Activity activity, View rootLayout, String title, String url, WebView webView, String u, Dialog dialog, boolean show) {
        if (activity == null || rootLayout == null) return;

        LinearLayout textGroup = rootLayout.findViewById(R.id.textGroup);
        TextView overflowURL = rootLayout.findViewById(R.id.overflowURL);
        TextView overflowMessage = rootLayout.findViewById(R.id.overflowMessage);
        TextView menuTitle = rootLayout.findViewById(R.id.overflowTitle);
        FloatingActionButton buttonProfile = rootLayout.findViewById(R.id.buttonProfile);

        int httpIndex = (url != null) ? url.indexOf("http") : -1;
        String onlyURL = (httpIndex >= 0) ? url.substring(httpIndex) : url;
        String domain = (onlyURL != null && !onlyURL.isEmpty()) ? domain(onlyURL) : "";

        if (menuTitle != null) menuTitle.setText(title != null ? title : "");

        if (overflowMessage != null) {
            boolean hasMsg = u != null && !u.isEmpty();
            overflowMessage.setText(hasMsg ? u : "");
            overflowMessage.setVisibility(hasMsg ? View.VISIBLE : View.GONE);
        }

        if (overflowURL != null) {
            overflowURL.setText(onlyURL != null ? onlyURL : "");
            if (!domain.isEmpty()) setHighlightedText(activity, overflowURL, domain, url);
        }

        FaviconHelper.setFavicon(activity, rootLayout, onlyURL, R.id.icon_start);

        if (textGroup != null && url != null) {
            textGroup.setOnClickListener(v -> {
                dismissDialog(dialog);
                DialogWebsiteInfo.show(activity, webView, null, title, url);
            });
        }

        BrowserController controller = NinjaWebView.getBrowserController();
        if (buttonProfile != null && controller != null && onlyURL != null) {
            controller.setProfileIcon(buttonProfile, onlyURL);

            buttonProfile.setOnClickListener(v -> {
                if (show) {
                    controller.showDialogFastToggle(domain, onlyURL, buttonProfile);
                    dismissDialog(dialog);
                } else {
                    CatToast.show(activity, "It is how it is.", 4);
                }
            });

            buttonProfile.setOnLongClickListener(v -> {
                getSp(activity).edit().putString("profile", "profileStandard").apply();
                controller.setProfileIcon(buttonProfile, onlyURL);
                if (!new ProfileList(activity).isWhite(onlyURL)) controller.reloadWebview();
                dismissDialog(dialog);
                return true;
            });
        }
    }

    private static void dismissDialog(Dialog dialog) {
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
    }

    public static void setupDialogDividers(@NonNull View targetView, View topDivider, View bottomDivider) {
        if (targetView instanceof RecyclerView || targetView instanceof NestedScrollView) {
            bindScrollableView(targetView, topDivider, bottomDivider);
        } else if (targetView instanceof ViewGroup container) {
            View scrollable = findScrollableView(container);
            if (scrollable != null) {
                bindScrollableView(scrollable, topDivider, bottomDivider);
            } else {
                container.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                    @Override
                    public void onLayoutChange(View v, int l, int t, int r, int b, int oL, int oT, int oR, int oB) {
                        View found = findScrollableView(container);
                        if (found != null) {
                            container.removeOnLayoutChangeListener(this);
                            bindScrollableView(found, topDivider, bottomDivider);
                        }
                    }
                });
            }
        }
    }

    private static void bindScrollableView(@NonNull View scrollable, View topDivider, View bottomDivider) {
        if (scrollable instanceof RecyclerView rv) {
            rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                    updateDividers(recyclerView, topDivider, bottomDivider);
                }
            });
        } else if (scrollable instanceof NestedScrollView nsv) {
            nsv.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener) (v, x, y, oldX, oldY) ->
                    updateDividers(v, topDivider, bottomDivider));
        }
        scrollable.addOnLayoutChangeListener((v, l, t, r, b, oL, oT, oR, oB) ->
                updateDividers(scrollable, topDivider, bottomDivider));
    }

    private static void updateDividers(@NonNull View scrollable, View topDivider, View bottomDivider) {
        if (scrollable.getVisibility() != View.VISIBLE) return;
        toggleDivider(topDivider, scrollable.canScrollVertically(-1));
        toggleDivider(bottomDivider, scrollable.canScrollVertically(1));
    }

    private static View findScrollableView(ViewGroup viewGroup) {
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View child = viewGroup.getChildAt(i);
            if (child instanceof RecyclerView || child instanceof NestedScrollView) return child;
            if (child instanceof ViewGroup vg) {
                View found = findScrollableView(vg);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void toggleDivider(View divider, boolean show) {
        if (divider == null) return;
        int targetVis = show ? View.VISIBLE : View.INVISIBLE;
        if (Boolean.TRUE.equals(divider.getTag()) == show && divider.getVisibility() == targetVis) return;

        divider.setTag(show);
        divider.animate().cancel();

        if (show) {
            if (divider.getVisibility() != View.VISIBLE) {
                divider.setAlpha(0f);
                divider.setVisibility(View.VISIBLE);
            }
            divider.animate().alpha(1f).setDuration(140).withEndAction(null).start();
        } else if (divider.getVisibility() == View.VISIBLE) {
            divider.animate().alpha(0f).setDuration(140).withEndAction(() -> divider.setVisibility(View.INVISIBLE)).start();
        }
    }

    public static void setupRecylerView(Context context, View dialogView, RecyclerView.Adapter<?> adapter) {
        RecyclerView recyclerView = dialogView.findViewById(R.id.recyclerView);
        if (recyclerView == null) return;

        View topDiv = dialogView.findViewById(R.id.scrollDividerTop);
        View botDiv = dialogView.findViewById(R.id.scrollDividerBottom);
        if (topDiv != null && botDiv != null) setupDialogDividers(recyclerView, topDiv, botDiv);

        int spanCount = (context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) ? 2 : 1;
        int topSpacing = context.getResources().getDimensionPixelSize(R.dimen.spacing_medium);

        recyclerView.setLayoutManager(new GridLayoutManager(context, spanCount));
        recyclerView.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override
            public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                int pos = parent.getChildAdapterPosition(view);
                if (pos != RecyclerView.NO_POSITION && pos < spanCount) outRect.top = topSpacing;
            }
        });
        recyclerView.setAdapter(adapter);
        attachFastScroller(recyclerView);
    }

    public static void attachFastScroller(@NonNull RecyclerView rv) {
        rv.setVerticalScrollBarEnabled(false);

        final float density = rv.getResources().getDisplayMetrics().density;
        final int thumbW = (int) (6 * density);
        final int thumbH = (int) (48 * density);
        final int touchW = (int) (32 * density);
        final int marginEnd = (int) (5 * density);
        final int bubbleH = (int) (48 * density);
        final int bubbleMarginEnd = (int) (12 * density);

        final int colorIdle = AppColors.colorOutlineVariant;
        final int colorActive = AppColors.colorSecondary;
        final int colorText = AppColors.colorOnSecondary;

        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(colorText);
        textPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, rv.getResources().getDisplayMetrics()));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);

        final boolean[] isDragging = {false};
        final float[] alpha = {0f};

        final ValueAnimator fadeAnim = ValueAnimator.ofFloat(0f, 1f);
        fadeAnim.setDuration(150);
        fadeAnim.addUpdateListener(anim -> {
            alpha[0] = (float) anim.getAnimatedValue();
            rv.invalidate();
        });

        final Runnable hideRunnable = () -> {
            fadeAnim.setFloatValues(alpha[0], 0f);
            fadeAnim.start();
        };

        final Consumer<Float> scrollToY = y -> {
            int maxOffset = rv.computeVerticalScrollRange() - rv.computeVerticalScrollExtent();
            if (maxOffset > 0) {
                float ratio = Math.max(0f, Math.min(1f, (y - thumbH / 2f) / (rv.getHeight() - thumbH)));
                rv.scrollBy(0, (int) (ratio * maxOffset) - rv.computeVerticalScrollOffset());
            }
        };

        rv.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override
            public void onDrawOver(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                if (alpha[0] <= 0f && !isDragging[0]) return;
                int range = parent.computeVerticalScrollRange();
                int extent = parent.computeVerticalScrollExtent();
                if (range <= extent) return;

                float ratio = (float) parent.computeVerticalScrollOffset() / (range - extent);
                float top = ratio * (parent.getHeight() - thumbH);
                float left = parent.getWidth() - thumbW - marginEnd;

                paint.setColor(isDragging[0] ? colorActive : colorIdle);
                paint.setAlpha(isDragging[0] ? 255 : (int) (128 * alpha[0]));
                c.drawRoundRect(left, top, left + thumbW, top + thumbH, thumbW / 2f, thumbW / 2f, paint);

                if (isDragging[0] && parent.getChildCount() > 0) {
                    int childIdx = Math.min(parent.getChildCount() - 1, Math.max(0, (int) (ratio * parent.getChildCount())));
                    String label = extractPreviewLabel(parent.getChildAt(childIdx));
                    if (!label.isEmpty()) {
                        float bubbleW = Math.max(bubbleH, textPaint.measureText(label) + 24 * density);
                        float bubbleR = left - bubbleMarginEnd;
                        float bubbleL = bubbleR - bubbleW;
                        float bubbleT = Math.max(marginEnd, Math.min(parent.getHeight() - bubbleH - marginEnd, top + (thumbH - bubbleH) / 2f));
                        float r = bubbleH / 2f;

                        paint.setColor(colorActive);
                        paint.setAlpha(255);
                        Path path = new Path();
                        path.addRoundRect(new RectF(bubbleL, bubbleT, bubbleR, bubbleT + bubbleH), new float[]{r, r, r, r, 0f, 0f, r, r}, Path.Direction.CW);
                        c.drawPath(path, paint);

                        Paint.FontMetrics fm = textPaint.getFontMetrics();
                        c.drawText(label, bubbleL + bubbleW / 2f, bubbleT + r - (fm.ascent + fm.descent) / 2f, textPaint);
                    }
                }
            }
        });

        rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy != 0 && !isDragging[0]) {
                    rv.removeCallbacks(hideRunnable);
                    if (alpha[0] < 1f && !fadeAnim.isRunning()) {
                        fadeAnim.setFloatValues(alpha[0], 1f);
                        fadeAnim.start();
                    }
                    rv.postDelayed(hideRunnable, 1500);
                }
            }
        });

        rv.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            @Override
            public boolean onInterceptTouchEvent(@NonNull RecyclerView r, @NonNull MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN
                        && alpha[0] > 0.1f
                        && e.getX() >= r.getWidth() - touchW
                        && r.computeVerticalScrollRange() > r.computeVerticalScrollExtent()) {
                    isDragging[0] = true;
                    fadeAnim.cancel();
                    alpha[0] = 1f;
                    r.removeCallbacks(hideRunnable);
                    scrollToY.accept(e.getY());
                    r.invalidate();
                    return true;
                }
                return false;
            }

            @Override
            public void onTouchEvent(@NonNull RecyclerView r, @NonNull MotionEvent e) {
                if (!isDragging[0]) return;
                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    scrollToY.accept(e.getY());
                } else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                    isDragging[0] = false;
                    r.postDelayed(hideRunnable, 1500);
                    r.invalidate();
                }
            }
        });
    }

    private static String extractPreviewLabel(View itemView) {
        if (itemView == null) return "";
        if (itemView.getParent() instanceof RecyclerView rv && rv.getAdapter() instanceof AdapterSearch) return "";

        Context context = itemView.getContext();
        SharedPreferences prefs = getSp(context);
        TextView dateView = itemView.findViewById(R.id.dateView);
        String dateText = (dateView != null && dateView.getText() != null) ? dateView.getText().toString().trim() : "";

        // 1. Verlauf (History)
        if (dateText.length() >= 10 && dateText.matches("^\\d{4}\\.\\d{2}\\.\\d{2}.*")) {
            if (prefs != null && prefs.getBoolean("sort_historyDomain", false)) {
                int urlStart = dateText.indexOf("http");
                String cleanDomain = domain(urlStart >= 0 ? dateText.substring(urlStart) : dateText);
                if (!cleanDomain.isEmpty()) return cleanDomain.substring(0, 1).toUpperCase(Locale.ROOT);
            }
            return dateText.substring(0, 10);
        }

        // 2. Lesezeichen: Domain
        boolean sortBookmarkByDomain = prefs != null && prefs.getBoolean("sort_bookmarkDomain", false);
        if (sortBookmarkByDomain && !dateText.isEmpty()) {
            String cleanDomain = domain(dateText);
            if (!cleanDomain.isEmpty()) return cleanDomain.substring(0, 1).toUpperCase(Locale.ROOT);
        }

        // 3. Lesezeichen: Icon/Farbe ("time")
        String sortBookmark = (prefs != null) ? prefs.getString("sort_bookmark", "title") : "title";
        if ("time".equals(sortBookmark) && !sortBookmarkByDomain) {
            ImageView iconEnd = itemView.findViewById(R.id.icon_end);
            if (iconEnd != null && iconEnd.getVisibility() == View.VISIBLE && iconEnd.getDrawable() != null) {
                int dotColor = sampleCenterColor(iconEnd.getDrawable());
                for (int i = 0; i < FILTER_COLORS.length; i++) {
                    int raw = ContextCompat.getColor(context, FILTER_COLORS[i]);
                    if (dotColor == raw || dotColor == MaterialColors.harmonizeWithPrimary(context, raw)) {
                        String suffix = String.format(Locale.US, "%02d", i + 1);
                        return prefs.getString("icon_" + suffix, context.getString(FILTER_NAMES[i]));
                    }
                }
            }
            return "—";
        }

        // 4. Lesezeichen: Name
        TextView titleView = itemView.findViewById(R.id.titleView);
        if (titleView != null && titleView.getText() != null) {
            String title = titleView.getText().toString().trim();
            if (!title.isEmpty()) return title.substring(0, 1).toUpperCase(Locale.ROOT);
        }
        return "";
    }

    private static int sampleCenterColor(Drawable d) {
        int w = Math.max(16, d.getIntrinsicWidth());
        int h = Math.max(16, d.getIntrinsicHeight());
        Rect oldBounds = d.copyBounds();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, w, h);
        d.draw(new Canvas(bmp));
        d.setBounds(oldBounds);
        int color = bmp.getPixel(w / 2, h / 2);
        bmp.recycle();
        return color;
    }

    public static class AppColors {

        // Deine eigenen Kurznamen
        @ColorInt public static int colorIdle;
        @ColorInt public static int colorActive;
        @ColorInt public static int colorText;

        // Primary
        @ColorInt public static int colorPrimary;
        @ColorInt public static int colorOnPrimary;
        @ColorInt public static int colorPrimaryContainer;
        @ColorInt public static int colorOnPrimaryContainer;

        // Secondary
        @ColorInt public static int colorSecondary;
        @ColorInt public static int colorOnSecondary;
        @ColorInt public static int colorSecondaryContainer;
        @ColorInt public static int colorOnSecondaryContainer;

        // Tertiary
        @ColorInt public static int colorTertiary;
        @ColorInt public static int colorOnTertiary;
        @ColorInt public static int colorTertiaryContainer;
        @ColorInt public static int colorOnTertiaryContainer;

        // Surface & Hintergründe
        @ColorInt public static int colorSurface;
        @ColorInt public static int colorOnSurface;
        @ColorInt public static int colorSurfaceVariant;
        @ColorInt public static int colorOnSurfaceVariant;
        @ColorInt public static int colorSurfaceContainerLowest;
        @ColorInt public static int colorSurfaceContainerLow;
        @ColorInt public static int colorSurfaceContainer;
        @ColorInt public static int colorSurfaceContainerHigh;
        @ColorInt public static int colorSurfaceContainerHighest;

        // Rahmen & Trennlinien
        @ColorInt public static int colorOutline;
        @ColorInt public static int colorOutlineVariant;

        // Error & Status
        @ColorInt public static int colorError;
        @ColorInt public static int colorOnError;
        @ColorInt public static int colorErrorContainer;
        @ColorInt public static int colorOnErrorContainer;

        public static void init(Context context) {
            // Deine eigenen Kurznamen
            colorIdle = resolve(context, com.google.android.material.R.attr.colorOutlineVariant, 0xFFCAC4D0);
            colorActive = resolve(context, com.google.android.material.R.attr.colorSecondary, 0xFF625B71);
            colorText = resolve(context, com.google.android.material.R.attr.colorOnSecondary, 0xFFFFFFFF);

            // Primary
            colorPrimary = resolve(context, com.google.android.material.R.attr.colorPrimaryFixed, 0xFF6750A4);
            colorOnPrimary = resolve(context, com.google.android.material.R.attr.colorOnPrimary, 0xFFFFFFFF);
            colorPrimaryContainer = resolve(context, com.google.android.material.R.attr.colorPrimaryContainer, 0xFFEADDFF);
            colorOnPrimaryContainer = resolve(context, com.google.android.material.R.attr.colorOnPrimaryContainer, 0xFF21005D);

            // Secondary
            colorSecondary = resolve(context, com.google.android.material.R.attr.colorSecondary, 0xFF625B71);
            colorOnSecondary = resolve(context, com.google.android.material.R.attr.colorOnSecondary, 0xFFFFFFFF);
            colorSecondaryContainer = resolve(context, com.google.android.material.R.attr.colorSecondaryContainer, 0xFFE8DEF8);
            colorOnSecondaryContainer = resolve(context, com.google.android.material.R.attr.colorOnSecondaryContainer, 0xFF1D192B);

            // Tertiary
            colorTertiary = resolve(context, com.google.android.material.R.attr.colorTertiary, 0xFF7D5260);
            colorOnTertiary = resolve(context, com.google.android.material.R.attr.colorOnTertiary, 0xFFFFFFFF);
            colorTertiaryContainer = resolve(context, com.google.android.material.R.attr.colorTertiaryContainer, 0xFFFFD8E4);
            colorOnTertiaryContainer = resolve(context, com.google.android.material.R.attr.colorOnTertiaryContainer, 0xFF31111D);

            // Surface & Hintergründe
            colorSurface = resolve(context, com.google.android.material.R.attr.colorSurface, 0xFFFEF7FF);
            colorOnSurface = resolve(context, com.google.android.material.R.attr.colorOnSurface, 0xFF1D1B20);
            colorSurfaceVariant = resolve(context, com.google.android.material.R.attr.colorSurfaceVariant, 0xFFE7E0EC);
            colorOnSurfaceVariant = resolve(context, com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFF49454F);
            colorSurfaceContainerLowest = resolve(context, com.google.android.material.R.attr.colorSurfaceContainerLowest, 0xFFFFFFFF);
            colorSurfaceContainerLow = resolve(context, com.google.android.material.R.attr.colorSurfaceContainerLow, 0xFFF7F2FA);
            colorSurfaceContainer = resolve(context, com.google.android.material.R.attr.colorSurfaceContainer, 0xFFF3EDF7);
            colorSurfaceContainerHigh = resolve(context, com.google.android.material.R.attr.colorSurfaceContainerHigh, 0xFFECE6F0);
            colorSurfaceContainerHighest = resolve(context, com.google.android.material.R.attr.colorSurfaceContainerHighest, 0xFFE6E0E9);

            // Rahmen & Trennlinien
            colorOutline = resolve(context, com.google.android.material.R.attr.colorOutline, 0xFF79747E);
            colorOutlineVariant = resolve(context, com.google.android.material.R.attr.colorOutlineVariant, 0xFFCAC4D0);

            // Error & Status (nutzt android.R.attr.colorError als universellen Standard)
            colorError = resolve(context, android.R.attr.colorError, 0xFFB3261E);
            colorOnError = resolve(context, com.google.android.material.R.attr.colorOnError, 0xFFFFFFFF);
            colorErrorContainer = resolve(context, com.google.android.material.R.attr.colorErrorContainer, 0xFFF9DEDC);
            colorOnErrorContainer = resolve(context, com.google.android.material.R.attr.colorOnErrorContainer, 0xFF410E0B);
        }

        @ColorInt
        private static int resolve(Context context, @AttrRes int attr, @ColorInt int fallback) {
            return MaterialColors.getColor(context, attr, fallback);
        }
    }
}
