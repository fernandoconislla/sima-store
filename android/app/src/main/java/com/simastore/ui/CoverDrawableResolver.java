package com.simastore.ui;

import androidx.annotation.DrawableRes;
import com.simastore.R;

/**
 * The 20 WebP covers are bundled into drawable-nodpi so every screen
 * (including the offline catalog and encrypted library) uses the same art.
 * IDs are authoritative; old backend image paths do not remap new games.
 */
public final class CoverDrawableResolver {
    private CoverDrawableResolver() {}

    @DrawableRes
    public static int resolve(int gameId, String imagePath) {
        switch (gameId) {
            case 1001: return R.drawable.cover_game_1001;
            case 1002: return R.drawable.cover_game_1002;
            case 1003: return R.drawable.cover_game_1003;
            case 1004: return R.drawable.cover_game_1004;
            case 1005: return R.drawable.cover_game_1005;
            case 1006: return R.drawable.cover_game_1006;
            case 1007: return R.drawable.cover_game_1007;
            case 1008: return R.drawable.cover_game_1008;
            case 1009: return R.drawable.cover_game_1009;
            case 1010: return R.drawable.cover_game_1010;
            case 1011: return R.drawable.cover_game_1011;
            case 1012: return R.drawable.cover_game_1012;
            case 1013: return R.drawable.cover_game_1013;
            case 1014: return R.drawable.cover_game_1014;
            case 1015: return R.drawable.cover_game_1015;
            case 1016: return R.drawable.cover_game_1016;
            case 1017: return R.drawable.cover_game_1017;
            case 1018: return R.drawable.cover_game_1018;
            case 1019: return R.drawable.cover_game_1019;
            case 1020: return R.drawable.cover_game_1020;
            default: return R.drawable.ic_sima_controller;
        }
    }
}
