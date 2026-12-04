package com.simastore.security;

import static org.junit.Assert.*;
import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class RootDetectorDeviceTest {
    @Test public void rootProbeDoesNotCrashOnAndroid() throws Exception {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Throwable[] failure = { null };
        Thread worker = new Thread(() -> {
            try { RootDetector.isRooted(c); }
            catch (Throwable error) { failure[0] = error; }
        });
        worker.start();
        worker.join(20000);
        if (worker.isAlive()) {
            worker.interrupt();
            fail("Root check exceeded 20 seconds");
        }
        if (failure[0] != null) throw new AssertionError("M7 crashed", failure[0]);
    }
}
