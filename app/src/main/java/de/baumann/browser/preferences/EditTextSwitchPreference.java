package de.baumann.browser.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.preference.EditTextPreference;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;

import com.google.android.material.checkbox.MaterialCheckBox;

import de.baumann.browser.R;
import de.baumann.browser.unit.HelperUtils;

public class EditTextSwitchPreference extends EditTextPreference {
    private String switchKey;
    private boolean defaultValue;
    private final boolean hasXmlIcon;

    private static final int[] FILTER_COLORS = {
            R.color.red, R.color.pink, R.color.purple, R.color.blue, R.color.teal,
            R.color.green, R.color.lime, R.color.yellow, R.color.orange, R.color.brown, R.color.grey
    };

    public EditTextSwitchPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWidgetLayoutResource(R.layout.preference_checkbox_widget);
        hasXmlIcon = (getIcon() != null);

        if (attrs != null) {
            try (TypedArray a = context.getTheme().obtainStyledAttributes(attrs, R.styleable.EditTextSwitchPreference, 0, 0)) {
                switchKey = a.getString(R.styleable.EditTextSwitchPreference_editTextSwitchKey);
                defaultValue = a.getBoolean(R.styleable.EditTextSwitchPreference_editTextSwitchKeyDefaultValue, false);
            }
        }

        if (!hasXmlIcon) {
            boolean isFilter = isFilterPreference();
            if (isFilter) {
                setIcon(R.drawable.icon_circle);
            }
            setIconSpaceReserved(isFilter);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        Context ctx = getContext();

        setupCheckBox(holder, ctx);
        setupIcon(holder, ctx);
    }

    private void setupCheckBox(PreferenceViewHolder holder, Context ctx) {
        MaterialCheckBox box = (MaterialCheckBox) holder.findViewById(R.id.custom_checkbox_widget);
        if (box == null || switchKey == null) return;

        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(ctx);
        box.setOnCheckedChangeListener(null);
        box.setChecked(sp.getBoolean(switchKey, defaultValue));
        box.setFocusable(true);
        box.setClickable(true);
        box.setEnabled(true);
        box.setOnCheckedChangeListener((b, checked) -> sp.edit().putBoolean(switchKey, checked).apply());
    }

    private void setupIcon(PreferenceViewHolder holder, Context ctx) {
        ImageView iconView = (ImageView) holder.findViewById(android.R.id.icon);
        View iconFrame = holder.findViewById(android.R.id.icon_frame);
        if (iconView == null) return;

        if (hasXmlIcon) {
            ColorStateList tint = resolveDefaultIconTint(ctx);
            ImageViewCompat.setImageTintList(iconView, tint);
            setIconVisibility(iconView, iconFrame, true);
            return;
        }

        int filterColor = resolveFilterColor(ctx);
        if (filterColor != 0) {
            iconView.setImageResource(R.drawable.icon_circle);
            ImageViewCompat.setImageTintList(iconView, ColorStateList.valueOf(filterColor));
            setIconVisibility(iconView, iconFrame, true);
        } else {
            iconView.setImageDrawable(null);
            ImageViewCompat.setImageTintList(iconView, null);
            setIconVisibility(iconView, iconFrame, false);
        }
    }

    private ColorStateList resolveDefaultIconTint(Context ctx) {
        TypedValue typedValue = new TypedValue();
        boolean resolved = ctx.getTheme().resolveAttribute(androidx.appcompat.R.attr.colorControlNormal, typedValue, true)
                || ctx.getTheme().resolveAttribute(android.R.attr.colorControlNormal, typedValue, true);

        if (resolved) {
            if (typedValue.resourceId != 0) {
                return ContextCompat.getColorStateList(ctx, typedValue.resourceId);
            }
            return ColorStateList.valueOf(typedValue.data);
        }
        return null;
    }

    private void setIconVisibility(ImageView iconView, View iconFrame, boolean visible) {
        int visibility = visible ? View.VISIBLE : View.GONE;
        iconView.setVisibility(visibility);
        if (iconFrame != null) {
            iconFrame.setVisibility(visibility);
        }
    }

    private boolean isFilterPreference() {
        return switchKey != null && switchKey.startsWith("filter_");
    }

    private int resolveFilterColor(Context ctx) {
        if (!isFilterPreference()) return 0;

        try {
            int num = Integer.parseInt(switchKey.substring(7));
            if (num >= 1 && num <= 11) {
                return ContextCompat.getColor(ctx, FILTER_COLORS[num - 1]);
            } else if (num == 12) {
                return HelperUtils.AppColors.colorSecondaryContainer;
            }
        } catch (NumberFormatException ignored) {
        }
        return 0;
    }
}
