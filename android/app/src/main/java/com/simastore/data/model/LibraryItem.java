package com.simastore.data.model;

public class LibraryItem {
    private final int gameId;
    private final String title;
    private final String platform;
    private final String image;
    private final String licenseKey;
    private final int orderId;
    private final String purchasedAt;
    // Position in the current user's encrypted snapshot. -1 for API objects.
    private final int licenseSlot;

    public LibraryItem(
            int gameId,
            String title,
            String platform,
            String image,
            String licenseKey,
            int orderId,
            String purchasedAt
    ) {
        this(gameId, title, platform, image, licenseKey, orderId, purchasedAt, -1);
    }

    public LibraryItem(int gameId, String title, String platform, String image,
            String licenseKey, int orderId, String purchasedAt, int licenseSlot) {
        this.gameId = gameId;
        this.title = title;
        this.platform = platform;
        this.image = image;
        this.licenseKey = licenseKey;
        this.orderId = orderId;
        this.purchasedAt = purchasedAt;
        this.licenseSlot = licenseSlot;
    }

    public int getGameId() {
        return gameId;
    }

    public String getTitle() {
        return title;
    }

    public String getPlatform() {
        return platform;
    }

    public String getImage() {
        return image;
    }

    public String getLicenseKey() {
        return licenseKey;
    }

    public int getOrderId() {
        return orderId;
    }

    public String getPurchasedAt() {
        return purchasedAt;
    }

    public int getLicenseSlot() {
        return licenseSlot;
    }
}
