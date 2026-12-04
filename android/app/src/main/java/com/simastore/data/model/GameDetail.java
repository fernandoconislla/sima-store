package com.simastore.data.model;

public class GameDetail extends Game {
    private final String description;
    private final String platform;

    public GameDetail(
            int id,
            String title,
            double price,
            String currency,
            String image,
            String description,
            String platform
    ) {
        this(id, title, price, currency, image, description, platform, false);
    }

    public GameDetail(int id, String title, double price, String currency, String image,
                      String description, String platform, boolean purchased) {
        super(id, title, price, currency, image, purchased);
        this.description = description;
        this.platform = platform;
    }

    public String getDescription() {
        return description;
    }

    public String getPlatform() {
        return platform;
    }
}
