package com.simastore.ui;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.simastore.data.api.ApiException;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ApiErrorPresentationTest {
    private ApiErrorPresentation result(int status, String code, boolean network) {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        return ApiErrorPresentation.describe(context,
                new ApiException(status, code, "Backend technical detail", network));
    }

    @Test public void connectionAndOfflineErrorsHaveDistinctRecoveryActions() {
        assertEquals(ApiErrorPresentation.Action.OPEN_LAB,
                result(0, "manual_offline", true).action);
        assertEquals(ApiErrorPresentation.Action.OPEN_LAB,
                result(0, "server_not_configured", true).action);
        assertEquals(ApiErrorPresentation.Action.RETRY,
                result(0, "network_error", true).action);
        assertEquals(ApiErrorPresentation.Action.RETRY,
                result(500, "http_500", false).action);
    }

    @Test public void authenticationAndPermissionsAreNotNetworkFailures() {
        assertEquals(ApiErrorPresentation.Action.SIGN_IN,
                result(401, "http_401", false).action);
        assertEquals(ApiErrorPresentation.Action.NONE,
                result(403, "http_403", false).action);
        assertEquals(ApiErrorPresentation.Action.NONE,
                result(409, "conflict", false).action);
    }

    @Test public void login401IsNotDisplayedAsExpiredStoredSession() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ApiException unauthorized = new ApiException(401, "unauthorized", "secret", false);
        assertEquals(context.getString(com.simastore.R.string.api_error_credentials),
                ApiErrorPresentation.authenticationMessage(context, unauthorized));
    }
}
