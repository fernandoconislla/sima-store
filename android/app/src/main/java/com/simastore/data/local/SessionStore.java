package com.simastore.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import com.simastore.data.model.User;

public class SessionStore {
    private static final String PREFS_NAME = "sima_session";
    private static final String KEY_TOKEN = "jwt_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_EMAIL = "user_email";
    private static final String KEY_USER_PHONE = "user_phone";
    private static final String KEY_USER_BILLING_ADDRESS = "user_billing_address";
    private static final String KEY_USER_DATE_OF_BIRTH = "user_date_of_birth";
    private static final String KEY_USER_LAST_LOGIN_IP = "user_last_login_ip";

    private final SharedPreferences prefs;

    public SessionStore(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isLoggedIn() {
        String token = getToken();
        return token != null && !token.isEmpty() && getUserId() > 0;
    }

    public String getToken() {
        return prefs.getString(KEY_TOKEN, "");
    }

    public int getUserId() {
        return prefs.getInt(KEY_USER_ID, -1);
    }

    public User getUser() {
        int id = getUserId();
        if (id <= 0) {
            return null;
        }
        String name = prefs.getString(KEY_USER_NAME, "");
        String email = prefs.getString(KEY_USER_EMAIL, "");
        return new User(id, name, email,
                prefs.getString(KEY_USER_PHONE, ""),
                prefs.getString(KEY_USER_BILLING_ADDRESS, ""),
                prefs.getString(KEY_USER_DATE_OF_BIRTH, ""),
                prefs.getString(KEY_USER_LAST_LOGIN_IP, ""));
    }

    public void saveSession(String token, User user) {
        prefs.edit()
                .putString(KEY_TOKEN, token)
                .putInt(KEY_USER_ID, user.getId())
                .putString(KEY_USER_NAME, user.getName())
                .putString(KEY_USER_EMAIL, user.getEmail())
                .putString(KEY_USER_PHONE, user.getPhone())
                .putString(KEY_USER_BILLING_ADDRESS, user.getBillingAddress())
                .putString(KEY_USER_DATE_OF_BIRTH, user.getDateOfBirth())
                .putString(KEY_USER_LAST_LOGIN_IP, user.getLastLoginIp())
                .apply();
    }

    public void updateUser(User user) {
        prefs.edit()
                .putInt(KEY_USER_ID, user.getId())
                .putString(KEY_USER_NAME, user.getName())
                .putString(KEY_USER_EMAIL, user.getEmail())
                .putString(KEY_USER_PHONE, user.getPhone())
                .putString(KEY_USER_BILLING_ADDRESS, user.getBillingAddress())
                .putString(KEY_USER_DATE_OF_BIRTH, user.getDateOfBirth())
                .putString(KEY_USER_LAST_LOGIN_IP, user.getLastLoginIp())
                .apply();
    }

    public void clear() {
        prefs.edit().clear().apply();
    }
}
