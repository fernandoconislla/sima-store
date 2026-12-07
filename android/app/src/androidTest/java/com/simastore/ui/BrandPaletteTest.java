package com.simastore.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.graphics.Color;
import android.content.res.ColorStateList;

import androidx.core.content.ContextCompat;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.simastore.R;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Shared SIMA Store / LLM Game Store branding regression.
 * Semantic error, success and disabled colors are intentionally independent.
 */
@RunWith(AndroidJUnit4.class)
public class BrandPaletteTest {
    @Test public void baseIdentityMatchesOfficialThreeColors() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals(Color.rgb(21, 24, 21), ContextCompat.getColor(c, R.color.sima_navy));
        assertEquals(Color.rgb(57, 255, 20), ContextCompat.getColor(c, R.color.sima_blue));
        assertEquals(Color.rgb(57, 255, 20), ContextCompat.getColor(c, R.color.sima_violet));
        assertEquals(Color.WHITE, ContextCompat.getColor(c, R.color.sima_white));
    }

    @Test public void resetLabIsRedOnlyWhileEnabled() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ColorStateList background = ContextCompat.getColorStateList(
                c, R.color.sima_destructive_background_selector);
        ColorStateList foreground = ContextCompat.getColorStateList(
                c, R.color.sima_destructive_text_selector);
        assertNotNull(background);
        assertNotNull(foreground);
        assertEquals(ContextCompat.getColor(c, R.color.sima_error),
                background.getColorForState(new int[]{android.R.attr.state_enabled}, 0));
        assertEquals(ContextCompat.getColor(c, R.color.sima_disabled),
                background.getColorForState(new int[]{-android.R.attr.state_enabled}, 0));
        assertEquals(ContextCompat.getColor(c, R.color.sima_white),
                foreground.getColorForState(new int[]{android.R.attr.state_enabled}, 0));
        assertEquals(ContextCompat.getColor(c, R.color.sima_white_70),
                foreground.getColorForState(new int[]{-android.R.attr.state_enabled}, 0));
    }

    @Test public void primaryActionHasReadableEnabledAndDisabledColors() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ColorStateList background = ContextCompat.getColorStateList(
                c, R.color.sima_primary_background_selector);
        ColorStateList foreground = ContextCompat.getColorStateList(
                c, R.color.sima_primary_text_selector);
        assertNotNull(background);
        assertNotNull(foreground);
        assertEquals(ContextCompat.getColor(c, R.color.sima_blue),
                background.getColorForState(new int[]{android.R.attr.state_enabled}, 0));
        assertEquals(ContextCompat.getColor(c, R.color.sima_navy),
                foreground.getColorForState(new int[]{android.R.attr.state_enabled}, 0));
        assertEquals(ContextCompat.getColor(c, R.color.sima_disabled),
                background.getColorForState(new int[]{-android.R.attr.state_enabled}, 0));
    }
}
