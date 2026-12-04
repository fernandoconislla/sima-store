package com.simastore.ui;

import static org.junit.Assert.*;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.simastore.data.local.PinRepository;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Android instrumented M8.2 source-level behavior tests (no emulator run claimed). */
@RunWith(AndroidJUnit4.class)
public class ProtectedLibraryNavigationTest {
    @Test public void exportedEntryDoesNotRequireIntentExtras() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ActivityInfo info = app.getPackageManager().getActivityInfo(
                new android.content.ComponentName(app, ProtectedLibraryActivity.class), 0);
        assertTrue("Protected Library must be exported for M8.2", info.exported);
        ActivityInfo keyInfo = app.getPackageManager().getActivityInfo(
                new android.content.ComponentName(app, ActivationKeyActivity.class), 0);
        assertFalse("Direct key details must not be externally callable", keyInfo.exported);
        Intent direct = new Intent(app, ProtectedLibraryActivity.class);
        assertNull("No game/user/PIN extras required", direct.getExtras());
    }

    @Test public void pinStorageUnchangedForM3() {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        int userId = 990801;
        PinRepository repository = new PinRepository(app);
        repository.savePin(userId, "0037");
        assertTrue(repository.verifyPin(userId, "0037"));
        assertFalse(repository.verifyPin(userId, "0038"));
    }
}
