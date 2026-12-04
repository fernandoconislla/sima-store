package com.simastore.data.model;

public class OrderItem {
    private final int gameId;
    private final String title;
    private final double price;

    public OrderItem(int gameId, String title, double price) {
        this.gameId = gameId;
        this.title = title;
        this.price = price;
    }

    public int getGameId() {
        return gameId;
    }

    public String getTitle() {
        return title;
    }

    public double getPrice() {
        return price;
    }
}
