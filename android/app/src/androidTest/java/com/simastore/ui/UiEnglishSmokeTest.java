package com.simastore.ui;

import static org.junit.Assert.*;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.simastore.R;

import org.junit.Test;
import org.junit.runner.RunWith;

/** UI language regression guard; run on emulator or physical Android device. */
@RunWith(AndroidJUnit4.class)
public class UiEnglishSmokeTest {
    @Test public void keyScreensAndNetworkPromptsUseEnglish() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("Sign in", c.getString(R.string.login_title));
        assertEquals("Enter a valid email address.", c.getString(R.string.error_email_invalid));
        assertEquals("Configure your server to get started",
                c.getString(R.string.server_not_configured_title));
        assertEquals("Configure server", c.getString(R.string.server_configure_action));
        assertEquals("My library", c.getString(R.string.library_title));
        assertEquals("Order history", c.getString(R.string.orders_title));
        assertEquals("Your cart", c.getString(R.string.cart_title));
        assertEquals("My profile", c.getString(R.string.profile_title));
        assertEquals("Set up your local PIN", c.getString(R.string.pin_setup_title));
        assertTrue(c.getString(R.string.network_error, "192.0.2.1:8100")
                .startsWith("Could not connect to the server"));
    }
}
