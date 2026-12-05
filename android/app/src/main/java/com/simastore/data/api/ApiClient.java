package com.simastore.data.api;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.simastore.data.local.CatalogConnectionState;
import com.simastore.data.local.ServerConfigStore;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.AuthToken;
import com.simastore.data.model.Game;
import com.simastore.data.model.GameDetail;
import com.simastore.data.model.LibraryItem;
import com.simastore.data.model.Order;
import com.simastore.data.model.User;
import com.simastore.security.LabServiceCredential;

import org.json.JSONObject;

import org.json.JSONException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ApiClient {
    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 12000;

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ServerConfigStore serverConfigStore;
    private final CatalogConnectionState connectionState;
    private final SessionStore sessionStore;

    public ApiClient(Context context) {
        this.serverConfigStore = new ServerConfigStore(context);
        this.connectionState = new CatalogConnectionState(context);
        this.sessionStore = new SessionStore(context);
    }

    public void register(String name, String email, String password, ApiCallback<User> callback) {
        execute(
                "POST",
                "/api/auth/register",
                null,
                () -> JsonParsers.buildRegisterJson(name, email, password),
                JsonParsers::parseUser,
                callback
        );
    }

    public void login(String email, String password, ApiCallback<AuthToken> callback) {
        execute(
                "POST",
                "/api/auth/login",
                null,
                () -> JsonParsers.buildLoginJson(email, password),
                JsonParsers::parseToken,
                callback
        );
    }

    public void getMe(String token, ApiCallback<User> callback) {
        execute(
                "GET",
                "/api/me",
                token,
                null,
                JsonParsers::parseUser,
                callback
        );
    }

    public void getGames(String query, ApiCallback<List<Game>> callback) {
        String path = "/api/games";
        if (query != null && !query.trim().isEmpty()) {
            String encoded = Uri.encode(query.trim());
            path = "/api/games?q=" + encoded;
        }
        executePublicCatalog(path, JsonParsers::parseGames, callback);
    }

    public void getGameDetail(int gameId, ApiCallback<GameDetail> callback) {
        executePublicCatalog("/api/games/" + gameId, JsonParsers::parseGameDetail, callback);
    }

    /**
     * Public catalog endpoints include ownership when a session is valid.
     * A rejected saved JWT must not lock guests out of public game information.
     * Retry just once without Authorization; never retry protected endpoints.
     * Clear only the rejected session, so an intervening login is not removed.
     */
    private <T> void executePublicCatalog(String path, ResponseParser<T> parser,
            ApiCallback<T> callback) {
        final String token = sessionStore.isLoggedIn() ? sessionStore.getToken() : null;
        if (token == null || token.isEmpty()) {
            execute("GET", path, null, null, parser, callback);
            return;
        }
        execute("GET", path, token, null, parser, new ApiCallback<T>() {
            @Override public void onSuccess(T response) {
                callback.onSuccess(response);
            }

            @Override public void onError(ApiException error) {
                if (!error.isUnauthorized()) {
                    callback.onError(error);
                    return;
                }
                // The active account may have changed while the request was running.
                if (!token.equals(sessionStore.getToken())) {
                    callback.onError(error);
                    return;
                }
                sessionStore.clear();
                // No token is sent on this second and final public catalog request.
                execute("GET", path, null, null, parser, callback);
            }
        });
    }

    public void createOrder(String token, List<Integer> gameIds, ApiCallback<Order> callback) {
        execute(
                "POST",
                "/api/orders",
                token,
                () -> JsonParsers.buildCreateOrderJson(gameIds),
                JsonParsers::parseOrder,
                callback
        );
    }

    /** Demo-only reset: Guest-accessible, authorized by an embedded lab credential. */
    public void resetLab(ApiCallback<Boolean> callback) {
        execute(
                "POST",
                "/api/lab/reset",
                null,
                null,
                body -> "reset".equals(new JSONObject(body).getString("status")),
                callback,
                "X-Lab-Reset-Code",
                LabServiceCredential.LAB_RESET_API_KEY
        );
    }

    public void getOrders(String token, ApiCallback<List<Order>> callback) {
        execute(
                "GET",
                "/api/orders",
                token,
                null,
                JsonParsers::parseOrders,
                callback
        );
    }

    public void getLibrary(String token, ApiCallback<List<LibraryItem>> callback) {
        execute(
                "GET",
                "/api/library",
                token,
                null,
                JsonParsers::parseLibrary,
                callback
        );
    }

    /**
     * M1: validate one of the user's fictitious game licenses with the existing
     * separate FastAPI service. Intentionally uses an APK-embedded service key.
     * This does not use (or replace) the customer's JWT.
     */
    public void validateLicense(int gameId, String licenseKey, ApiCallback<Boolean> callback) {
        if (gameId <= 0 || licenseKey == null || licenseKey.trim().isEmpty()) {
            postError(callback, new ApiException(0, "invalid_license", "Invalid license.", false));
            return;
        }
        execute(
                "POST",
                "/license-validator/api/licenses/validate",
                null,
                () -> new JSONObject().put("game_id", gameId)
                        .put("license_key", licenseKey).toString(),
                body -> new JSONObject(body).getBoolean("valid"),
                callback,
                "X-API-Key",
                LabServiceCredential.LICENSE_VALIDATOR_API_KEY
        );
    }

    private <T> void execute(
            String method,
            String path,
            String bearerToken,
            BodySupplier bodySupplier,
            ResponseParser<T> parser,
            ApiCallback<T> callback
    ) {
        execute(method, path, bearerToken, bodySupplier, parser, callback, null, null);
    }

    private <T> void execute(
            String method,
            String path,
            String bearerToken,
            BodySupplier bodySupplier,
            ResponseParser<T> parser,
            ApiCallback<T> callback,
            String headerName,
            String headerValue
    ) {
        if (connectionState.isManuallyOffline()) {
            postError(callback, manualOfflineError());
            return;
        }
        String baseUrl = serverConfigStore.getBaseUrl();
        if (baseUrl == null || baseUrl.isEmpty()) {
            postError(callback, new ApiException(
                    0,
                    "server_not_configured",
                    "Configure the server IP address and port first.",
                    true
            ));
            return;
        }

        EXECUTOR.execute(() -> {
            if (connectionState.isManuallyOffline()) {
                postError(callback, manualOfflineError());
                return;
            }
            HttpURLConnection connection = null;
            try {
                URL url = new URL(baseUrl + path);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod(method);
                connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
                connection.setReadTimeout(READ_TIMEOUT_MS);
                connection.setRequestProperty("Accept", "application/json");
                if (headerName != null && headerValue != null) {
                    connection.setRequestProperty(headerName, headerValue);
                }

                if (bearerToken != null && !bearerToken.isEmpty()) {
                    connection.setRequestProperty("Authorization", "Bearer " + bearerToken);
                }

                if (bodySupplier != null) {
                    String requestBody = bodySupplier.get();
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                    byte[] bytes = requestBody.getBytes(StandardCharsets.UTF_8);
                    connection.setFixedLengthStreamingMode(bytes.length);
                    try (OutputStream os = connection.getOutputStream()) {
                        os.write(bytes);
                    }
                }

                int status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 300
                        ? connection.getInputStream()
                        : connection.getErrorStream();
                String responseBody = readStream(stream);

                if (connectionState.isManuallyOffline()) {
                    postError(callback, manualOfflineError());
                } else if (status >= 200 && status < 300) {
                    T parsed = parser.parse(responseBody);
                    postSuccess(callback, parsed);
                } else {
                    postError(callback, JsonParsers.parseApiError(status, responseBody));
                }
            } catch (JSONException e) {
                postError(callback, new ApiException(
                        0,
                        "invalid_json",
                        "Invalid server response.",
                        false
                ));
            } catch (IOException e) {
                postError(callback, new ApiException(
                        0,
                        "network_error",
                        "Could not connect to " + serverConfigStore.getDisplayAddress(),
                        true
                ));
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private static ApiException manualOfflineError() {
        return new ApiException(0, "manual_offline", "Offline mode is enabled in Lab Settings.", true);
    }

    private static String readStream(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    private <T> void postSuccess(ApiCallback<T> callback, T result) {
        mainHandler.post(() -> {
            if (connectionState.isManuallyOffline()) callback.onError(manualOfflineError());
            else callback.onSuccess(result);
        });
    }

    private <T> void postError(ApiCallback<T> callback, ApiException error) {
        mainHandler.post(() -> callback.onError(error));
    }

    private interface BodySupplier {
        String get() throws JSONException;
    }

    private interface ResponseParser<T> {
        T parse(String body) throws JSONException;
    }
}
