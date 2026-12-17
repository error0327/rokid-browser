package de.baumann.browser.view;

import static android.view.View.GONE;
import static android.view.View.VISIBLE;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import de.baumann.browser.R;
import de.baumann.browser.unit.MenuHelper;

public class AdapterMenuSettings extends RecyclerView.Adapter<AdapterMenuSettings.ViewHolder> {

    private final List<MenuItemOverflow> itemList;

    public AdapterMenuSettings(List<MenuItemOverflow> itemList) {
        this.itemList = itemList;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_list, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MenuItemOverflow item = itemList.get(position);
        Context context = holder.itemView.getContext();

        // Titel und Icon sauber über MenuHelper setzen
        holder.textView.setText(MenuHelper.getTitle(context, item.getTitle()));
        holder.imageView.setImageResource(item.getIconResId());

        // 1. Alte Listener entfernen
        holder.checkBox.setVisibility(VISIBLE);
        holder.checkBox.setFocusable(false);
        holder.rowCardView.setFocusable(true);
        holder.checkBox.setOnCheckedChangeListener(null);
        holder.rowCardView.setOnClickListener(null);

        // 2. Visuellen Status setzen
        holder.checkBox.setChecked(item.isSelected());
        holder.checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> item.setSelected(isChecked));

        // 4. Listener auf die gesamte Karte (item_CardViewItem) legen
        holder.rowCardView.setClickable(true);
        holder.rowCardView.setOnClickListener(v -> {
            boolean nextState = !item.isSelected();
            item.setSelected(nextState);
            int currentPos = holder.getBindingAdapterPosition();
            if (currentPos != RecyclerView.NO_POSITION) {
                notifyItemChanged(currentPos);
            }
        });
    }

    @Override
    public int getItemCount() {
        return itemList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView textView;
        final ImageView imageView;
        final CheckBox checkBox;
        final CardView rowCardView;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            textView = itemView.findViewById(R.id.titleView);
            imageView = itemView.findViewById(R.id.icon_start);
            checkBox = itemView.findViewById(R.id.item_checkBox);
            rowCardView = itemView.findViewById(R.id.item_CardViewItem);

            TextView tv = itemView.findViewById(R.id.dateView);
            if (tv != null) {
                tv.setVisibility(GONE);
            }
        }
    }
}