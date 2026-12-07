package com.simastore.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.simastore.R;
import com.simastore.data.model.LibraryItem;

import java.util.ArrayList;
import java.util.List;

public class LibraryAdapter extends RecyclerView.Adapter<LibraryAdapter.ViewHolder> {
    public interface OnViewKeyClickListener {
        void onViewKeyClick(LibraryItem item);
    }

    private final List<LibraryItem> items = new ArrayList<>();
    private final OnViewKeyClickListener listener;

    public LibraryAdapter(OnViewKeyClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<LibraryItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_library, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        LibraryItem item = items.get(position);
        Context context = holder.itemView.getContext();
        GameCoverLoader.load(holder.ivCover, item.getImage());
        holder.tvPlatform.setText(item.getPlatform());
        holder.tvTitle.setText(item.getTitle());
        holder.tvOrderInfo.setText(context.getString(R.string.order_number_format, item.getOrderId()));
        boolean purchasedGame = item.getGameId() > 0;
        String purchasedAt = PurchasedDateFormatter.format(item.getPurchasedAt());
        holder.tvPurchaseDate.setVisibility(purchasedGame && !purchasedAt.isEmpty()
                ? View.VISIBLE : View.GONE);
        if (purchasedGame && !purchasedAt.isEmpty()) {
            holder.tvPurchaseDate.setText(
                    context.getString(R.string.library_purchase_date_format, purchasedAt));
        }
        // M4 UNION results use a synthetic negative game ID: show the data,
        // but never offer a license-key action for a non-purchased game.
        holder.btnViewKey.setVisibility(purchasedGame ? View.VISIBLE : View.GONE);
        holder.btnViewKey.setOnClickListener(purchasedGame
                ? v -> listener.onViewKeyClick(item) : null);
    }

    @Override
    public void onViewRecycled(@NonNull ViewHolder holder) {
        GameCoverLoader.clear(holder.ivCover);
        super.onViewRecycled(holder);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivCover;
        final TextView tvPlatform;
        final TextView tvTitle;
        final TextView tvOrderInfo;
        final TextView tvPurchaseDate;
        final MaterialButton btnViewKey;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivCover = itemView.findViewById(R.id.ivCover);
            tvPlatform = itemView.findViewById(R.id.tvPlatform);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvOrderInfo = itemView.findViewById(R.id.tvOrderInfo);
            tvPurchaseDate = itemView.findViewById(R.id.tvPurchaseDate);
            btnViewKey = itemView.findViewById(R.id.btnViewKey);
        }
    }
}
