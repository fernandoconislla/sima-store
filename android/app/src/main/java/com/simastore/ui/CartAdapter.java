package com.simastore.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.simastore.R;
import com.simastore.data.model.Game;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.ViewHolder> {
    public interface OnRemoveClickListener {
        void onRemoveClick(Game game);
    }

    private final List<Game> items = new ArrayList<>();
    private final OnRemoveClickListener listener;

    public CartAdapter(OnRemoveClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Game> newItems) {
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
                .inflate(R.layout.item_cart, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Game game = items.get(position);
        GameCoverLoader.load(holder.ivCover, game.getImage());
        holder.tvTitle.setText(game.getTitle());
        holder.tvPrice.setText(PriceFormatter.format(game.getCurrency(), game.getPrice()));
        holder.btnRemove.setOnClickListener(v -> listener.onRemoveClick(game));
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
        final TextView tvTitle;
        final TextView tvPrice;
        final ImageButton btnRemove;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivCover = itemView.findViewById(R.id.ivCover);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvPrice = itemView.findViewById(R.id.tvPrice);
            btnRemove = itemView.findViewById(R.id.btnRemove);
        }
    }
}
