package com.simastore.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.simastore.R;
import com.simastore.data.model.Order;
import com.simastore.data.model.OrderItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.ViewHolder> {
    private final List<Order> items = new ArrayList<>();

    public void submitList(List<Order> newItems) {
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
                .inflate(R.layout.item_order, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Order order = items.get(position);
        Context context = holder.itemView.getContext();
        holder.tvOrderId.setText(context.getString(R.string.order_number_format, order.getId()));
        holder.tvOrderTotal.setText(PriceFormatter.format(order.getCurrency(), order.getTotal()));
        holder.tvOrderDate.setText(order.getCreatedAt());

        StringBuilder sb = new StringBuilder();
        List<OrderItem> orderItems = order.getItems();
        for (int i = 0; i < orderItems.size(); i++) {
            OrderItem oi = orderItems.get(i);
            if (i > 0) {
                sb.append('\n');
            }
            sb.append("• ").append(oi.getTitle())
                    .append(" — " + PriceFormatter.format(order.getCurrency(), oi.getPrice()));
        }
        holder.tvOrderItems.setText(sb.toString());
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvOrderId;
        final TextView tvOrderTotal;
        final TextView tvOrderDate;
        final TextView tvOrderItems;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvOrderId = itemView.findViewById(R.id.tvOrderId);
            tvOrderTotal = itemView.findViewById(R.id.tvOrderTotal);
            tvOrderDate = itemView.findViewById(R.id.tvOrderDate);
            tvOrderItems = itemView.findViewById(R.id.tvOrderItems);
        }
    }
}
