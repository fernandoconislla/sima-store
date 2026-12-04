package com.simastore.security;

import android.util.Log;
import com.simastore.data.model.User;

/** M6 training vulnerability: seven fictional GET /api/me profile fields in Logcat. */
public final class M6PrivacyLogger {
    public static final String TAG = "SIMA_LOGIN";

    private M6PrivacyLogger() {}

    /** Only call after both authentication and GET /api/me have succeeded. */
    public static void logProfile(User user) {
        Log.d(TAG, "user_id=" + user.getId());
        Log.d(TAG, "name=" + user.getName());
        Log.d(TAG, "email=" + user.getEmail());
        Log.d(TAG, "phone=" + user.getPhone());
        Log.d(TAG, "billing_address=" + user.getBillingAddress());
        Log.d(TAG, "date_of_birth=" + user.getDateOfBirth());
        Log.d(TAG, "last_login_ip=" + user.getLastLoginIp());
    }
}
