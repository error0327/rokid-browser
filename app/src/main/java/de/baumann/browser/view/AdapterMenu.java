package de.baumann.browser.view;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;

import java.util.List;
import java.util.Locale;

import de.baumann.browser.R;

public class AdapterMenu extends RecyclerView.Adapter<AdapterMenu.ViewHolder> {

    private final List<MenuItem> gridItems;
    private final OnItemClickListener listener;
    private final boolean isFilterDialog;
    private final String[] filterNames;
    private final int[] resolvedFilterColors;

    private static final int[] FILTER_COLOR_RES_IDS = {
            0,
            R.color.red, R.color.pink, R.color.purple, R.color.blue,
            R.color.teal, R.color.green, R.color.lime, R.color.yellow,
            R.color.orange, R.color.brown, R.color.grey
    };

    private static final int[] FILTER_DEFAULT_STRINGS = {
            0,
            R.string.color_red, R.string.color_pink, R.string.color_purple, R.string.color_blue,
            R.string.color_teal, R.string.color_green, R.string.color_lime, R.string.color_yellow,
            R.string.color_orange, R.string.color_brown, R.string.color_grey
    };

    public interface OnItemClickListener {
        void onItemClick(MenuItem item, int position);
    }

    // Standard-Konstruktor für normale Menüs
    public AdapterMenu(Context context, List<MenuItem> gridItems, OnItemClickListener listener) {
        this(context, gridItems, false, listener);
    }

    // Erweiterter Konstruktor (für das Filter-Menü isFilterDialog = true übergeben)
    public AdapterMenu(Context context, List<MenuItem> gridItems, boolean isFilterDialog, OnItemClickListener listener) {
        this.gridItems = gridItems;
        this.isFilterDialog = isFilterDialog;
        this.listener = listener;
        this.filterNames = new String[FILTER_COLOR_RES_IDS.length];
        this.resolvedFilterColors = new int[FILTER_COLOR_RES_IDS.length];

        if (isFilterDialog) {
            SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(context);
            for (int i = 1; i < FILTER_COLOR_RES_IDS.length; i++) {
                int rawColor = ResourcesCompat.getColor(context.getResources(), FILTER_COLOR_RES_IDS[i], context.getTheme());
                resolvedFilterColors[i] = MaterialColors.harmonizeWithPrimary(context, rawColor);

                String prefKey = String.format(Locale.US, "icon_%02d", i);
                filterNames[i] = sp.getString(prefKey, context.getString(FILTER_DEFAULT_STRINGS[i]));
            }
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_overflow, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MenuItem item = gridItems.get(position);
        Context context = holder.itemView.getContext();
        String text = item.title();

        holder.titleTextView.setText(text);

        if (isFilterDialog) {
            int filterIndex = 0;
            for (int i = 1; i < filterNames.length; i++) {
                if (text.equals(filterNames[i])) {
                    filterIndex = i;
                    break;
                }
            }

            if (filterIndex != 0) {
                holder.iconImageView.clearColorFilter();
                Drawable drawable = ContextCompat.getDrawable(context, R.drawable.icon_circle);
                if (drawable != null) {
                    drawable = drawable.mutate();
                    if (drawable instanceof LayerDrawable) {
                        Drawable fillLayer = ((LayerDrawable) drawable).findDrawableByLayerId(R.id.filter_fill);
                        if (fillLayer != null) {
                            DrawableCompat.setTint(fillLayer, resolvedFilterColors[filterIndex]);
                        }
                    }
                    holder.iconImageView.setImageDrawable(drawable);
                }
                holder.iconImageView.setVisibility(View.VISIBLE);
            } else {
                holder.iconImageView.setVisibility(View.GONE);
            }
        } else {
            holder.iconImageView.setVisibility(View.VISIBLE);
            try {
                holder.iconImageView.setImageResource(item.data());
            } catch (Exception e) {
                Log.e("FOSS Browser", "Icon-Error: " + e);
            }
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemClick(item, holder.getBindingAdapterPosition());
            }
        });
    }

    @Override
    public int getItemCount() {
        return gridItems.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView iconImageView;
        final TextView titleTextView;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            iconImageView = itemView.findViewById(R.id.gridIcon);
            titleTextView = itemView.findViewById(R.id.gridTitle);
        }
    }
}