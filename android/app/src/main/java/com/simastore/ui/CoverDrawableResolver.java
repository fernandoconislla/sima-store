package com.simastore.ui;

import androidx.annotation.DrawableRes;

import com.simastore.R;

public final class CoverDrawableResolver {
    private CoverDrawableResolver() {
    }

    @DrawableRes
    public static int resolve(int gameId, String imagePath) {
        if (imagePath != null) {
            if (imagePath.contains("neon-protocol")) {
                return R.drawable.cover_neon_protocol;
            }
            if (imagePath.contains("void-runner")) {
                return R.drawable.cover_void_runner;
            }
            if (imagePath.contains("arcane-frontier")) {
                return R.drawable.cover_arcane_frontier;
            }
            if (imagePath.contains("echoes-of-titan")) {
                return R.drawable.cover_echoes_of_titan;
            }
            if (imagePath.contains("pixel-odyssey")) {
                return R.drawable.cover_pixel_odyssey;
            }
        }

        switch (gameId) {
            case 1001:
                return R.drawable.cover_neon_protocol;
            case 1002:
                return R.drawable.cover_void_runner;
            case 1003:
                return R.drawable.cover_arcane_frontier;
            case 1004:
                return R.drawable.cover_echoes_of_titan;
            case 1005:
                return R.drawable.cover_pixel_odyssey;
            default:
                return R.drawable.ic_sima_controller;
        }
    }
}
