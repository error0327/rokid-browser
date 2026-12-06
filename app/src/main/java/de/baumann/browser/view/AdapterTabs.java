package de.baumann.browser.view;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.util.List;

import de.baumann.browser.R;
import de.baumann.browser.browser.AlbumController;
import de.baumann.browser.browser.BrowserContainer;
import de.baumann.browser.browser.BrowserController;
import de.baumann.browser.database.FaviconHelper;
import de.baumann.browser.unit.HelperUtils;

public class AdapterTabs extends RecyclerView.Adapter<AdapterTabs.TabViewHolder> {

    public static final String PAYLOAD_UPDATE_META = "PAYLOAD_UPDATE_META";
    public static final String PAYLOAD_UPDATE_FAVICON = "PAYLOAD_UPDATE_FAVICON";
    public static final String PAYLOAD_ACTIVE_STATE = "PAYLOAD_ACTIVE_STATE";

    private final Context context;
    private final BrowserController browserController;
    private AlbumController activeAlbum;

    public AdapterTabs(Context context, BrowserController browserController) {
        this.context = context;
        this.browserController = browserController;
    }

    public void setActiveAlbum(AlbumController newActiveAlbum) {
        AlbumController oldActiveAlbum = this.activeAlbum;
        this.activeAlbum = newActiveAlbum;

        if (oldActiveAlbum != null) {
            int oldPos = BrowserContainer.list().indexOf(oldActiveAlbum);
            if (oldPos != -1) {
                notifyItemChanged(oldPos, PAYLOAD_ACTIVE_STATE);
            }
        }
        if (newActiveAlbum != null) {
            int newPos = BrowserContainer.list().indexOf(newActiveAlbum);
            if (newPos != -1) {
                notifyItemChanged(newPos, PAYLOAD_ACTIVE_STATE);
            }
        }
    }

    public void updateAlbumMeta(AlbumController album) {
        int index = BrowserContainer.list().indexOf(album);
        if (index != -1) {
            notifyItemChanged(index, PAYLOAD_UPDATE_META);
        }
    }

    public void updateAlbumFavicon(AlbumController album) {
        int index = BrowserContainer.list().indexOf(album);
        if (index != -1) {
            notifyItemChanged(index, PAYLOAD_UPDATE_FAVICON);
        }
    }

    @NonNull
    @Override
    public TabViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_list, parent, false);
        return new TabViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TabViewHolder holder, int position) {
        AlbumController album = BrowserContainer.list().get(position);
        bindTitleAndUrl(holder, album);
        bindFavicon(holder, album);
        bindActiveState(holder, album);

        holder.albumCardView.setOnClickListener(view -> {
            int currentPos = holder.getBindingAdapterPosition();
            if (currentPos != RecyclerView.NO_POSITION) {
                AlbumController targetAlbum = BrowserContainer.list().get(currentPos);
                if (targetAlbum != activeAlbum) {
                    browserController.showAlbum(targetAlbum);
                }
                browserController.hideOverview();
            }
        });

        holder.albumCardView.setOnLongClickListener(v -> {
            int currentPos = holder.getBindingAdapterPosition();
            if (currentPos != RecyclerView.NO_POSITION) {
                browserController.showOverflow(
                        null,
                        1,
                        holder.albumTitle.getText().toString(),
                        holder.albumUrl.getText().toString(),
                        null,
                        null,
                        0
                );
            }
            return true;
        });

        holder.albumClose.setImageResource(R.drawable.icon_tab_remove);
        holder.albumClose.setVisibility(View.VISIBLE);
        holder.albumClose.setOnClickListener(view -> {
            int currentPos = holder.getBindingAdapterPosition();
            if (currentPos != RecyclerView.NO_POSITION) {
                AlbumController targetAlbum = BrowserContainer.list().get(currentPos);
                browserController.removeAlbum(targetAlbum);
                if (BrowserContainer.size() < 2) {
                    browserController.hideOverview();
                }
            }
        });
    }

    @Override
    public void onBindViewHolder(@NonNull TabViewHolder holder, int position, @NonNull List<Object> payloads) {
        if (payloads.isEmpty()) {
            super.onBindViewHolder(holder, position, payloads);
            return;
        }
        AlbumController album = BrowserContainer.list().get(position);
        for (Object payload : payloads) {
            if (PAYLOAD_UPDATE_META.equals(payload)) {
                bindTitleAndUrl(holder, album);
                bindFavicon(holder, album);
            } else if (PAYLOAD_UPDATE_FAVICON.equals(payload)) {
                bindFavicon(holder, album);
            } else if (PAYLOAD_ACTIVE_STATE.equals(payload)) {
                bindActiveState(holder, album);
            }
        }
    }

    private void bindTitleAndUrl(TabViewHolder holder, AlbumController album) {
        String title = album.getAlbumTitle();
        String url = album.getAlbumUrl();

        holder.albumTitle.setText(title != null ? title : "");
        holder.albumUrl.setText(url != null ? url : "");

        if (url != null && !url.isEmpty()) {
            HelperUtils.setHighlightedText(context, holder.albumUrl, HelperUtils.domain(url), url);
        }
    }

    private void bindFavicon(TabViewHolder holder, AlbumController album) {
        Bitmap liveIcon = album.getFavicon();
        String url = album.getAlbumUrl();

        if (liveIcon != null) {
            holder.iconStart.setImageBitmap(liveIcon);
        } else if (url != null && !url.isEmpty()) {
            FaviconHelper.setFavicon(context, holder.itemView, url, R.id.icon_start);
        } else {
            holder.iconStart.setImageResource(R.drawable.icon_edit);
        }
    }

    private void bindActiveState(TabViewHolder holder, AlbumController album) {
        int color = (album == activeAlbum)
                ? HelperUtils.AppColors.colorSecondaryContainer
                : HelperUtils.AppColors.colorSurfaceContainerHighest;

        holder.albumCardView.setCardBackgroundColor(color);
    }

    @Override
    public int getItemCount() {
        return BrowserContainer.size();
    }

    public static class TabViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView albumCardView;
        final ImageView iconStart;
        final TextView albumTitle;
        final TextView albumUrl;
        final ImageView albumClose;

        TabViewHolder(@NonNull View itemView) {
            super(itemView);
            albumCardView = itemView.findViewById(R.id.item_CardViewItem);
            iconStart = itemView.findViewById(R.id.icon_start);
            albumTitle = itemView.findViewById(R.id.titleView);
            albumUrl = itemView.findViewById(R.id.dateView);
            albumClose = itemView.findViewById(R.id.icon_end);
        }
    }
}
