package de.baumann.browser.view;

import static android.view.View.GONE;
import static android.view.View.VISIBLE;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import de.baumann.browser.R;
import de.baumann.browser.database.FaviconHelper;

public class AdapterProfileList extends RecyclerView.Adapter<AdapterProfileList.ViewHolder> {

    private final List<String> list;
    private OnDeleteClickListener deleteListener;

    public interface OnDeleteClickListener {
        void onDeleteClick(View view, int position, String domain);
    }

    public AdapterProfileList(List<String> list) {
        this.list = list;
    }

    public void setOnDeleteClickListener(OnDeleteClickListener listener) {
        this.deleteListener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_list, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        String domain = list.get(position);
        holder.domain.setText(domain);
        holder.dateView.setVisibility(GONE);
        holder.deleteEntry.setVisibility(VISIBLE);

        // Favicon laden
        FaviconHelper.setFavicon(holder.itemView.getContext(), holder.itemView, domain, R.id.icon_start);

        View row = holder.itemView.findViewById(R.id.item_CardViewItem);
        row.setFocusable(true);
        row.setOnClickListener(v -> holder.deleteEntry.performClick());
        holder.deleteEntry.setFocusable(false);
        holder.deleteEntry.setOnClickListener(v -> {
            if (deleteListener != null) {
                int currentPos = holder.getBindingAdapterPosition();
                if (currentPos != RecyclerView.NO_POSITION) {
                    deleteListener.onDeleteClick(v, currentPos, list.get(currentPos));
                }
            }
        });

    }

    @Override
    public int getItemCount() {
        return list != null ? list.size() : 0;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView domain;
        final TextView dateView;
        final ImageView deleteEntry;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            domain = itemView.findViewById(R.id.titleView);
            dateView = itemView.findViewById(R.id.dateView);
            deleteEntry = itemView.findViewById(R.id.icon_end);
        }
    }
}