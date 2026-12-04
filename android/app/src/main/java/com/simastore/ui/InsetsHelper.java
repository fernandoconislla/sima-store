package com.simastore.ui;

import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public final class InsetsHelper {
    private InsetsHelper() {
    }

    public static void applySystemBarPadding(View rootView) {
        final int initialLeft = rootView.getPaddingLeft();
        final int initialTop = rootView.getPaddingTop();
        final int initialRight = rootView.getPaddingRight();
        final int initialBottom = rootView.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(
                    initialLeft + bars.left,
                    initialTop + bars.top,
                    initialRight + bars.right,
                    initialBottom + bars.bottom
            );
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(rootView);
    }

    public static void applyTopInsets(View topView) {
        final int topLeft = topView.getPaddingLeft();
        final int topInitial = topView.getPaddingTop();
        final int topRight = topView.getPaddingRight();
        final int topBottom = topView.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(topView, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(topLeft + bars.left, topInitial + bars.top, topRight + bars.right, topBottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(topView);
    }

    public static void applyTopAndBottomInsets(View topView, View bottomView) {
        final int topLeft = topView.getPaddingLeft();
        final int topInitial = topView.getPaddingTop();
        final int topRight = topView.getPaddingRight();
        final int topBottom = topView.getPaddingBottom();

        final int bottomLeft = bottomView.getPaddingLeft();
        final int bottomTop = bottomView.getPaddingTop();
        final int bottomRight = bottomView.getPaddingRight();
        final int bottomInitial = bottomView.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(topView, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(topLeft + bars.left, topInitial + bars.top, topRight + bars.right, topBottom);
            return windowInsets;
        });

        ViewCompat.setOnApplyWindowInsetsListener(bottomView, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bottomLeft + bars.left, bottomTop, bottomRight + bars.right, bottomInitial + bars.bottom);
            return windowInsets;
        });

        ViewCompat.requestApplyInsets(topView);
        ViewCompat.requestApplyInsets(bottomView);
    }
}
