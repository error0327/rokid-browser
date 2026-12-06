package de.baumann.browser.view;

import android.annotation.SuppressLint;
import android.content.Context;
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
        int stringResId = context.getResources().getIdentifier(technicalKey, "string", context.getPackageName());
        holder.titleTextView.setText(stringResId != 0 ? context.getString(stringResId) : technicalKey);
        holder.iconImageView.setImageResource(item.getIconResId());
    }

    @Override
    public int getItemCount() {
        return gridItems.size();
    }

    public class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView iconImageView;
        final TextView titleTextView;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            iconImageView = itemView.findViewById(R.id.gridIcon);
            titleTextView = itemView.findViewById(R.id.gridTitle);

            itemView.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && listener != null) {
                    listener.onItemClick(gridItems.get(pos));
                }
            });
        }
    }
}