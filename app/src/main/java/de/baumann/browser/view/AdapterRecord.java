package de.baumann.browser.view;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

import de.baumann.browser.R;
import de.baumann.browser.database.Record;
import de.baumann.browser.unit.FaviconLoader;
import de.baumann.browser.unit.HelperUtils;

public class AdapterRecord extends RecyclerView.Adapter<AdapterRecord.RecordViewHolder> {

    public interface OnRecordClickListener {
        void onItemClick(Record record, int position);
        void onItemLongClick(View anchorView, Record record, int position);
    }

    private final Context context;
    private final List<Record> list;
    private final SimpleDateFormat sdf = new SimpleDateFormat("yyyy.MM.dd", Locale.getDefault());
    private final FaviconLoader faviconLoader;
    private final OnRecordClickListener listener;

    private static final int[] COLOR_RES_IDS = {
            0, R.color.grey, R.color.brown, R.color.orange, R.color.yellow,
            R.color.lime, R.color.green, R.color.teal, R.color.blue,
            R.color.purple, R.color.pink, R.color.red
    };
    private final int[] resolvedColors = new int[COLOR_RES_IDS.length];

    public AdapterRecord(Context context, List<Record> list, OnRecordClickListener listener) {
        this.context = context;
        this.list = list;
        this.listener = listener;
        this.faviconLoader = new FaviconLoader(context);

        for (int i = 1; i < COLOR_RES_IDS.length; i++) {
            int rawColor = ResourcesCompat.getColor(context.getResources(), COLOR_RES_IDS[i], null);
            resolvedColors[i] = MaterialColors.harmonizeWithPrimary(context, rawColor);
        }
    }

    @NonNull
    @Override
    public RecordViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_list, parent, false);
        return new RecordViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecordViewHolder holder, int position) {
        Record record = list.get(position);
        String url = record.getUrl();
        long time = record.getTime();

        holder.title.setText(record.getTitle());

        if (time > 1) {
            String timeString = sdf.format(new java.util.Date(time));
            String fullText = timeString + ": " + url;
            holder.time.setText(fullText);
            // WICHTIG: Wir übergeben hier 'null' als URL. Dadurch greift in deiner Methode
            // automatisch die Bedingung (url == null), und der Zeitstempel wird
            // in der auffälligen Farbe 'colorError' (z.B. Rot/Orange) hervorgehoben!
            // HelperUtils.setHighlightedText(context, holder.time, timeString, null);
            HelperUtils.setHighlightedText(context, holder.time, timeString, timeString);
        } else {
            holder.time.setText(url);
            // Für Bookmarks bleibt alles wie gehabt (nutzt die Whitelist-Prüfung mit der echten URL)
            HelperUtils.setHighlightedText(context, holder.time, HelperUtils.domain(url), url);
        }

        // Farbiger Kreis mit Outlined-Rahmen rechts (icon_end)
        int filter = (int) record.getIconColor();
        if (filter >= 1 && filter < resolvedColors.length) {
            holder.iconEnd.clearColorFilter();
            Drawable drawable = ContextCompat.getDrawable(context, R.drawable.icon_circle);

            if (drawable != null) {
                drawable = drawable.mutate();
                if (drawable instanceof LayerDrawable) {
                    Drawable fillLayer = ((LayerDrawable) drawable).findDrawableByLayerId(R.id.filter_fill);
                    if (fillLayer != null) {
                        DrawableCompat.setTint(fillLayer, resolvedColors[filter]);
                    }
                }
                holder.iconEnd.setImageDrawable(drawable);
            }
            holder.iconEnd.setVisibility(View.VISIBLE);
        } else {
            holder.iconEnd.clearColorFilter();
            holder.iconEnd.setVisibility(View.GONE);
        }

        faviconLoader.load(url, holder.favicon);

        // Klick direkt auf cardView (mit Material-3-Ripple)
        holder.cardView.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION && listener != null) {
                listener.onItemClick(list.get(pos), pos);
            }
        });

        // Long-Click direkt auf cardView
        holder.cardView.setOnLongClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION && listener != null) {
                listener.onItemLongClick(holder.cardView, list.get(pos), pos);
            }
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return list != null ? list.size() : 0;
    }

    public static class RecordViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView time;
        final ImageView favicon;
        final ImageView iconEnd;
        final MaterialCardView cardView;

        RecordViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.titleView);
            time = itemView.findViewById(R.id.dateView);
            favicon = itemView.findViewById(R.id.icon_start);
            iconEnd = itemView.findViewById(R.id.icon_end);
            cardView = itemView.findViewById(R.id.item_CardViewItem);
        }
    }

}
