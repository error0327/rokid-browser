package de.baumann.browser.view;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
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
    private final boolean glassesMenu;
    private int selection = RecyclerView.NO_POSITION;

    public interface OnItemClickListener {
        void onItemClick(MenuItemOverflow item);
    }

    public AdapterMenuOverflow(List<MenuItemOverflow> gridItems, boolean glassesMenu, OnItemClickListener listener) {
        this.glassesMenu = glassesMenu;
        this.gridItems = gridItems;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = glassesMenu ? R.layout.rokid_menu_item : R.layout.item_overflow;
        View view = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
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
        holder.titleTextView.setMaxLines(glassesMenu || technicalKey.contains("\n") ? 2 : 1);
        holder.iconImageView.setImageResource(item.getIconResId());
        if (!glassesMenu) return;

        int section = item.getSection();
        holder.section.setVisibility(section == 0 ? View.GONE : View.VISIBLE);
        if (section != 0) holder.heading.setText(section);
        holder.value.setVisibility(item.getValue() == null ? View.GONE : View.VISIBLE);
        holder.value.setText(item.getValue());

        boolean selected = position == selection;
        holder.itemView.setSelected(selected);
        int ink = selected ? Color.BLACK : context.getColor(R.color.lens_green);
        int style = selected ? Typeface.BOLD : Typeface.NORMAL;
        holder.iconImageView.setColorFilter(ink);
        holder.titleTextView.setTextColor(ink);
        holder.titleTextView.setTypeface(null, style);
        holder.titleTextView.getPaint().setFakeBoldText(selected);
        holder.value.setTextColor(ink);
        holder.value.setTypeface(null, style);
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
        final View section;
        final TextView heading;
        final TextView value;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            iconImageView = itemView.findViewById(R.id.gridIcon);
            titleTextView = itemView.findViewById(R.id.gridTitle);

            section = itemView.findViewById(R.id.menuSection);
            heading = itemView.findViewById(R.id.menuHeading);
            value = itemView.findViewById(R.id.menuValue);
            View action = glassesMenu ? itemView.findViewById(R.id.menuAction) : itemView;
            action.setOnClickListener(v -> clickItem(getBindingAdapterPosition()));
        }
    }
}
