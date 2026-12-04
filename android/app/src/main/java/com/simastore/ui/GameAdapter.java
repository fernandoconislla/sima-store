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
import com.simastore.data.model.Game;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GameAdapter extends RecyclerView.Adapter<GameAdapter.ViewHolder> {
    public interface OnGameClickListener {
        void onGameClick(Game game);
    }

    private final List<Game> items = new ArrayList<>();
    private final OnGameClickListener listener;

    public GameAdapter(OnGameClickListener listener) {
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
                .inflate(R.layout.item_game, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Game game = items.get(position);
        Context context = holder.itemView.getContext();
        holder.ivCover.setImageResource(CoverDrawableResolver.resolve(game.getId(), game.getImage()));
        holder.tvBadge.setText(game.isPurchased() ? R.string.purchased
                : position == 0 ? R.string.store_featured_badge : R.string.platform_pc);
        holder.tvBadge.setBackgroundResource(game.isPurchased()
                ? R.drawable.bg_badge_purchased : R.drawable.bg_badge_violet);
        holder.tvBadge.setTextColor(androidx.core.content.ContextCompat.getColor(context,
                game.isPurchased() ? R.color.sima_success : R.color.sima_navy));
        holder.tvTitle.setText(game.getTitle());
        holder.tvPrice.setText(PriceFormatter.format(game.getCurrency(), game.getPrice()));
        // An M4 UNION row has a synthetic negative ID, not a purchasable game.
        boolean realGame = game.getId() > 0;
        holder.btnViewGame.setVisibility(realGame ? View.VISIBLE : View.GONE);
        holder.itemView.setOnClickListener(realGame
                ? v -> listener.onGameClick(game) : null);
        holder.btnViewGame.setOnClickListener(realGame
                ? v -> listener.onGameClick(game) : null);
        holder.ivCover.setContentDescription(context.getString(R.string.detail_title) + ": " + game.getTitle());
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivCover;
        final TextView tvBadge;
        final TextView tvTitle;
        final TextView tvPrice;
        final MaterialButton btnViewGame;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivCover = itemView.findViewById(R.id.ivCover);
            tvBadge = itemView.findViewById(R.id.tvBadge);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvPrice = itemView.findViewById(R.id.tvPrice);
            btnViewGame = itemView.findViewById(R.id.btnViewGame);
        }
    }
}
