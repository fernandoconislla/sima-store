package com.simastore.ui;

import androidx.annotation.Nullable;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Pure URL/key rules: no Android dependencies or game-ID mappings. */
public final class GameCoverUrl {
    private GameCoverUrl() {}

    @Nullable public static String resolve(String baseUrl, String imagePath) {
        if (baseUrl == null || imagePath == null
                || !imagePath.matches("/images/[A-Za-z0-9][A-Za-z0-9._/-]*\\.webp")
                || imagePath.contains("//")) return null;
        for (String part : imagePath.split("/")) {
            if (".".equals(part) || "..".equals(part)) return null;
        }
        try {
            URI base = new URI(baseUrl);
            if (!("http".equals(base.getScheme()) || "https".equals(base.getScheme()))
                    || base.getHost() == null || base.getPort() < 1
                    || base.getRawUserInfo() != null || base.getRawQuery() != null
                    || base.getRawFragment() != null
                    || (base.getRawPath() != null && !base.getRawPath().isEmpty()
                    && !"/".equals(base.getRawPath()))) return null;
            return baseUrl.replaceAll("/+$", "") + imagePath;
        } catch (Exception ignored) {
            return null;
        }
    }

    public static String diskKey(String url) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(url.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder(64);
            for (byte b : digest) {
                out.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
            }
            return out.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
