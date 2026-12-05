package com.simastore.ui;

import static org.junit.Assert.*;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.CatalogConnectionState;
import com.simastore.data.model.Game;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Android device regression for persistent, manual offline-only catalog mode. */
@RunWith(AndroidJUnit4.class)
public class ManualOfflineModeTest {
    @Test public void automaticOutageDoesNotToggleManualConnectionPreference() {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CatalogConnectionState state = new CatalogConnectionState(app);
        boolean oldManual = state.isManuallyOffline();
        boolean oldAutomatic = state.isOffline();
        try {
            state.setManuallyOffline(false);
            state.setOffline(true);
            assertFalse("An outage must not act as a manual disconnect",
                    new CatalogConnectionState(app).isManuallyOffline());
            assertTrue("Outage still enables the offline catalog fallback", state.isOffline());
            state.setOffline(false);
            assertFalse(state.isOffline());
            state.setManuallyOffline(true);
            state.setOffline(false);
            assertTrue("Manual disconnect must override network recovery", state.isOffline());
        } finally {
            state.setManuallyOffline(oldManual);
            state.setOffline(oldAutomatic);
        }
    }

    @Test public void manualDisconnectSurvivesNewStoreInstanceAndPreventsApiRequest() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CatalogConnectionState state = new CatalogConnectionState(app);
        boolean oldManual = state.isManuallyOffline();
        boolean oldAutomatic = state.isOffline();
        try {
            state.setOffline(false);
            state.setManuallyOffline(true);
            assertTrue(new CatalogConnectionState(app).isManuallyOffline());
            assertTrue(state.isOffline());
            state.setOffline(false);
            assertTrue("Automatic network recovery may not undo manual offline", state.isOffline());

            CountDownLatch done = new CountDownLatch(1);
            AtomicReference<ApiException> failure = new AtomicReference<>();
            new ApiClient(app).getGames("", new ApiCallback<List<Game>>() {
                @Override public void onSuccess(List<Game> games) { done.countDown(); }
                @Override public void onError(ApiException error) {
                    failure.set(error);
                    done.countDown();
                }
            });
            assertTrue("Must return a prompt offline error", done.await(3, TimeUnit.SECONDS));
            assertNotNull(failure.get());
            assertEquals("manual_offline", failure.get().getErrorCode());
        } finally {
            state.setManuallyOffline(oldManual);
            state.setOffline(oldAutomatic);
        }
    }
}
