package com.simastore.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

public class ServerConfigStore {
    private static final String PREFS_NAME = "sima_server_config";
    private static final String KEY_BASE_URL = "base_url";
    private static final String KEY_DISPLAY_ADDRESS = "display_address";

    private final SharedPreferences prefs;

    public ServerConfigStore(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isConfigured() {
        String url = getBaseUrl();
        return url != null && !url.isEmpty();
    }

    public String getBaseUrl() {
        return prefs.getString(KEY_BASE_URL, "");
    }

    public String getDisplayAddress() {
        return prefs.getString(KEY_DISPLAY_ADDRESS, "");
    }

    public boolean saveAddress(String rawInput) {
        ParsedServer parsed = parseAndNormalize(rawInput);
        if (parsed == null) {
            return false;
        }
        prefs.edit()
                .putString(KEY_BASE_URL, parsed.baseUrl)
                .putString(KEY_DISPLAY_ADDRESS, parsed.displayAddress)
                .apply();
        return true;
    }

    public void clear() {
        prefs.edit().clear().apply();
    }

    public static ParsedServer parseAndNormalize(String rawInput) {
        if (rawInput == null) {
            return null;
        }
        String trimmed = rawInput.trim();
        if (trimmed.isEmpty()) {
            return null;
        }

        String scheme = "http";
        String remainder = trimmed;
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://")) {
            scheme = "http";
            remainder = trimmed.substring(7);
        } else if (lower.startsWith("https://")) {
            scheme = "https";
            remainder = trimmed.substring(8);
        } else if (trimmed.contains("://")) {
            return null;
        }

        while (remainder.endsWith("/")) {
            remainder = remainder.substring(0, remainder.length() - 1);
        }
        if (remainder.contains("/") || remainder.contains("?") || remainder.contains("#") || remainder.contains(" ")) {
            return null;
        }

        int colonIndex = remainder.lastIndexOf(':');
        if (colonIndex <= 0 || colonIndex == remainder.length() - 1) {
            return null;
        }

        String host = remainder.substring(0, colonIndex).trim();
        String portText = remainder.substring(colonIndex + 1).trim();
        if (!isValidHost(host)) {
            return null;
        }

        int port;
        try {
            port = Integer.parseInt(portText);
        } catch (NumberFormatException e) {
            return null;
        }
        if (port < 1 || port > 65535) {
            return null;
        }

        String display = host + ":" + port;
        String baseUrl = scheme + "://" + display;
        return new ParsedServer(baseUrl, display);
    }

    private static boolean isValidHost(String host) {
        if (host.isEmpty() || host.length() > 253) {
            return false;
        }
        for (int i = 0; i < host.length(); i++) {
            char c = host.charAt(i);
            boolean valid = (c >= 'a' && c <= 'z')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9')
                    || c == '.'
                    || c == '-';
            if (!valid) {
                return false;
            }
        }
        return !host.startsWith(".") && !host.endsWith(".");
    }

    public static final class ParsedServer {
        public final String baseUrl;
        public final String displayAddress;

        public ParsedServer(String baseUrl, String displayAddress) {
            this.baseUrl = baseUrl;
            this.displayAddress = displayAddress;
        }
    }
}
