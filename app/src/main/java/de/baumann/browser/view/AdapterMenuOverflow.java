package de.baumann.browser.view;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import de.baumann.browser.R;

public class AdapterMenuOverflow extends RecyclerView.Adapter<AdapterMenuOverflow.ViewHolder> {

    private final List<MenuItemOverflow> gridItems;
    private final OnItemClickListener listener;
    private int selection = RecyclerView.NO_POSITION;

    public interface OnItemClickListener {
        void onItemClick(MenuItemOverflow item);
    }

    public AdapterMenuOverflow(List<MenuItemOverflow> gridItems, OnItemClickListener listener) {
        this.gridItems = gridItems;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_overflow, parent, false);
        return new ViewHolder(view);
    }

    @SuppressLint("DiscouragedApi")
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MenuItemOverflow item = gridItems.get(position);
        Context context = holder.itemView.getContext();

        String technicalKey = item.getTitle();
        int stringResId = item.getAction() != null ? 0 : context.getResources().getIdentifier(technicalKey, "string", context.getPackageName());
        holder.titleTextView.setText(stringResId != 0 ? context.getString(stringResId) : technicalKey);
        holder.titleTextView.setMaxLines(technicalKey.contains("\n") ? 2 : 1);
        holder.iconImageView.setImageResource(item.getIconResId());
        boolean selected = position == selection;
        if (selected) holder.itemView.setBackgroundResource(R.drawable.rokid_toolbar_selection);
        else holder.itemView.setBackground(holder.defaultBackground);
        holder.itemView.setSelected(selected);
    }

    @Override
    public int getItemCount() {
        return gridItems.size();
    }

    public int getSelection() {
        return selection;
    }

    public void select(int position) {
        int previous = selection;
        selection = position;
        if (previous != RecyclerView.NO_POSITION) notifyItemChanged(previous);
        notifyItemChanged(position);
    }

    public void clickSelected() {
        clickItem(selection);
    }

    private void clickItem(int position) {
        if (position >= 0 && position < gridItems.size() && listener != null) {
            listener.onItemClick(gridItems.get(position));
        }
    }

    public class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView iconImageView;
        final TextView titleTextView;
        final Drawable defaultBackground;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            iconImageView = itemView.findViewById(R.id.gridIcon);
            titleTextView = itemView.findViewById(R.id.gridTitle);

            defaultBackground = itemView.getBackground();
            itemView.setOnClickListener(v -> clickItem(getBindingAdapterPosition()));
        }
    }
}
