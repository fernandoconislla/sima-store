package com.simastore.data.model;

public class Game {
    private final int id;
    private final String title;
    private final double price;
    private final String currency;
    private final String image;
    private final boolean purchased;

    public Game(int id, String title, double price, String currency, String image) {
        this(id, title, price, currency, image, false);
    }

    public Game(int id, String title, double price, String currency, String image,
                boolean purchased) {
        this.purchased = purchased;
        this.id = id;
        this.title = title;
        this.price = price;
        this.currency = currency;
        this.image = image;
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public double getPrice() {
        return price;
    }

    public String getCurrency() {
        return currency;
    }

    public String getImage() {
        return image;
    }

    public boolean isPurchased() {
        return purchased;
    }
}
