package de.baumann.browser.view;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import de.baumann.browser.R;
import de.baumann.browser.database.Record;
import de.baumann.browser.unit.FaviconLoader;
import de.baumann.browser.unit.HelperUtils;

public class AdapterSearch extends RecyclerView.Adapter<AdapterSearch.SearchViewHolder> implements Filterable {

    private static final String PAYLOAD_HIGHLIGHT = "PAYLOAD_HIGHLIGHT";

    public interface OnSearchItemClickListener {
        void onItemClick(CompleteItem item);
        void onItemLongClick(View anchorView, CompleteItem item);
    }

    private final Context context;
    private final int layoutResId;
    private final List<CompleteItem> originalList = new ArrayList<>();
    private final List<CompleteItem> resultList = new ArrayList<>();
    private final CompleteFilter filter = new CompleteFilter();
    private final FaviconLoader faviconLoader;
    private final int cardBackgroundColor;
    private final OnSearchItemClickListener listener;
    private String currentSearchQuery = "";

    public AdapterSearch(Context context, int layoutResId, List<Record> recordList, OnSearchItemClickListener listener) {
        this.context = context;
        this.layoutResId = layoutResId;
        this.listener = listener;
        this.faviconLoader = new FaviconLoader(context);
        this.cardBackgroundColor = HelperUtils.AppColors.colorSurfaceContainerHighest;

        if (recordList != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy.MM.dd", Locale.getDefault());
            HashSet<CompleteItem> uniqueItems = new HashSet<>();

            for (Record r : recordList) {
                if (!TextUtils.isEmpty(r.getTitle()) && !r.getTitle().trim().isEmpty()
                        && !TextUtils.isEmpty(r.getUrl()) && !r.getUrl().trim().isEmpty()) {
                    uniqueItems.add(new CompleteItem(r.getTitle(), r.getUrl(), r.getTime(), sdf));
                }
            }
            originalList.addAll(uniqueItems);
            // Aufsteigend nach Zeit sortieren: Älteste oben, neueste ganz unten (nahe am Suchfeld)
            originalList.sort(Comparator.comparingLong(item -> item.time));
        }
    }

    @NonNull
    @Override
    public SearchViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(layoutResId, parent, false);
        return new SearchViewHolder(view, cardBackgroundColor);
    }

    @Override
    public void onBindViewHolder(@NonNull SearchViewHolder holder, int position, @NonNull List<Object> payloads) {
        if (!payloads.isEmpty() && payloads.contains(PAYLOAD_HIGHLIGHT)) {
            bindTextsAndHighlight(holder, resultList.get(position));
        } else {
            onBindViewHolder(holder, position);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull SearchViewHolder holder, int position) {
        CompleteItem item = resultList.get(position);
        bindTextsAndHighlight(holder, item);
        faviconLoader.load(item.url, holder.favicon);
    }

    private void bindTextsAndHighlight(@NonNull SearchViewHolder holder, @NonNull CompleteItem item) {
        holder.titleView.setText(item.title);
        holder.urlView.setText(item.displayUrl);

        if (!currentSearchQuery.isEmpty()) {
            HelperUtils.setHighlightedText(holder.titleView, currentSearchQuery, true);
            HelperUtils.setHighlightedText(holder.urlView, currentSearchQuery, true);
        }
    }

    @Override
    public int getItemCount() {
        return resultList.size();
    }

    @Override
    public Filter getFilter() {
        return filter;
    }

    public class SearchViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView albumCardView;
        final ImageView favicon;
        final TextView titleView;
        final TextView urlView;

        SearchViewHolder(@NonNull View view, int cardBackgroundColor) {
            super(view);
            albumCardView = view.findViewById(R.id.item_CardViewItem);
            favicon = view.findViewById(R.id.icon_start);
            titleView = view.findViewById(R.id.titleView);
            urlView = view.findViewById(R.id.dateView);
            albumCardView.setCardBackgroundColor(cardBackgroundColor);

            albumCardView.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && listener != null) {
                    listener.onItemClick(resultList.get(pos));
                }
            });

            albumCardView.setOnLongClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && listener != null) {
                    listener.onItemLongClick(albumCardView, resultList.get(pos));
                }
                return true;
            });
        }
    }

    private record FilterOutput(List<CompleteItem> items, DiffUtil.DiffResult diffResult) {}

    private class CompleteFilter extends Filter {
        @Override
        protected FilterResults performFiltering(CharSequence prefix) {
            FilterResults results = new FilterResults();
            List<CompleteItem> workList;

            if (TextUtils.isEmpty(prefix)) {
                workList = List.of();
            } else {
                String query = prefix.toString().toLowerCase(Locale.ROOT);

                List<CompleteItem> tier1StartsWith = new ArrayList<>(); // Beste Treffer (kommen ganz nach unten)
                List<CompleteItem> tier2WordStart  = new ArrayList<>(); // Mittlere Treffer (Mitte)
                List<CompleteItem> tier3Contains   = new ArrayList<>(); // Allgemeine Treffer (kommen nach oben)

                List<CompleteItem> sourceSnapshot = new ArrayList<>(originalList);

                for (CompleteItem item : sourceSnapshot) {
                    if (item.lowerTitle.startsWith(query) || item.cleanHost.startsWith(query)) {
                        tier1StartsWith.add(item);
                    } else if (item.lowerTitle.contains(" " + query) || item.lowerUrl.contains("." + query) || item.lowerUrl.contains("/" + query)) {
                        tier2WordStart.add(item);
                    } else if (item.lowerTitle.contains(query) || item.lowerUrl.contains(query) || item.formattedTime.contains(query)) {
                        tier3Contains.add(item);
                    }
                }

                // Reihenfolge: Schwächste oben -> Beste ganz unten am Daumen
                workList = new ArrayList<>(tier3Contains.size() + tier2WordStart.size() + tier1StartsWith.size());
                workList.addAll(tier3Contains);
                workList.addAll(tier2WordStart);
                workList.addAll(tier1StartsWith);
            }

            final List<CompleteItem> oldSnapshot = new ArrayList<>(resultList);
            final List<CompleteItem> newSnapshot = workList;

            DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return oldSnapshot.size();
                }

                @Override
                public int getNewListSize() {
                    return newSnapshot.size();
                }

                @Override
                public boolean areItemsTheSame(int oldPos, int newPos) {
                    return oldSnapshot.get(oldPos).equals(newSnapshot.get(newPos));
                }

                @Override
                public boolean areContentsTheSame(int oldPos, int newPos) {
                    return false;
                }

                @Override
                public Object getChangePayload(int oldPos, int newPos) {
                    return PAYLOAD_HIGHLIGHT;
                }
            });

            results.values = new FilterOutput(newSnapshot, diffResult);
            results.count = newSnapshot.size();
            return results;
        }

        @Override
        protected void publishResults(CharSequence constraint, FilterResults results) {
            currentSearchQuery = (constraint != null) ? constraint.toString() : "";

            if (results != null && results.values instanceof FilterOutput output) {
                resultList.clear();
                resultList.addAll(output.items);
                output.diffResult.dispatchUpdatesTo(AdapterSearch.this);
            } else {
                int oldSize = resultList.size();
                resultList.clear();
                notifyItemRangeRemoved(0, oldSize);
            }
        }
    }

    public static class CompleteItem {
        private final String title, url, displayUrl, formattedTime, lowerTitle, lowerUrl, cleanHost;
        private final long time;

        public String getTitle() { return title; }
        public String getUrl() { return url; }

        private CompleteItem(String title, String url, long time, SimpleDateFormat sdf) {
            this.title = title;
            this.url = url;
            this.time = time;
            this.lowerTitle = title.toLowerCase(Locale.ROOT);
            this.lowerUrl = url.toLowerCase(Locale.ROOT);
            this.cleanHost = extractCleanHost(this.lowerUrl);
            this.formattedTime = (time > 1) ? sdf.format(time) : "";
            this.displayUrl = !this.formattedTime.isEmpty() ? this.formattedTime + ": " + url : url;
        }

        private static String extractCleanHost(String lowerUrl) {
            String host = lowerUrl;
            if (host.startsWith("https://")) {
                host = host.substring(8);
            } else if (host.startsWith("http://")) {
                host = host.substring(7);
            }
            if (host.startsWith("www.")) {
                host = host.substring(4);
            }
            return host;
        }

        @Override
        public boolean equals(Object o) {
            return (o instanceof CompleteItem item) && item.title.equals(title) && item.url.equals(url);
        }

        @Override
        public int hashCode() {
            return title.hashCode() ^ url.hashCode();
        }
    }

    public void removeItemByUrl(String url) {
        if (TextUtils.isEmpty(url)) return;

        originalList.removeIf(item -> url.equals(item.getUrl()));

        for (int i = resultList.size() - 1; i >= 0; i--) {
            if (url.equals(resultList.get(i).getUrl())) {
                resultList.remove(i);
                notifyItemRemoved(i);
            }
        }
    }
}
