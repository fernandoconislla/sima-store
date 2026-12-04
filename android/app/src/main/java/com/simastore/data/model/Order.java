package com.simastore.data.model;

import java.util.Collections;
import java.util.List;

public class Order {
    private final int id;
    private final double total;
    private final String currency;
    private final String createdAt;
    private final List<OrderItem> items;

    public Order(int id, double total, String currency, String createdAt, List<OrderItem> items) {
        this.id = id;
        this.total = total;
        this.currency = currency;
        this.createdAt = createdAt;
        this.items = Collections.unmodifiableList(items);
    }

    public int getId() {
        return id;
    }

    public double getTotal() {
        return total;
    }

    public String getCurrency() {
        return currency;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public List<OrderItem> getItems() {
        return items;
    }
}
