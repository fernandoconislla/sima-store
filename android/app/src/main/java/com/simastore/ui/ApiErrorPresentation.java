package com.simastore.ui;

import android.content.Context;

import com.simastore.R;
import com.simastore.data.api.ApiException;

/**
 * Consistent user-facing API failures. Keep HTTP status/error codes in ApiException;
 * only presentation is translated here. Intentional OWASP lab behavior is unchanged.
 */
public final class ApiErrorPresentation {
    public enum Action { RETRY, SIGN_IN, OPEN_LAB, NONE }

    public final String title;
    public final String description;
    public final Action action;

    private ApiErrorPresentation(String title, String description, Action action) {
        this.title = title;
        this.description = description;
        this.action = action;
    }

    private static ApiErrorPresentation from(Context context, int title, int body, Action action) {
        return new ApiErrorPresentation(context.getString(title), context.getString(body), action);
    }

    public static ApiErrorPresentation describe(Context context, ApiException error) {
        String code = error.getErrorCode();
        if ("manual_offline".equals(code)) {
            return from(context, R.string.api_error_offline_title,
                    R.string.api_error_offline_body, Action.OPEN_LAB);
        }
        if ("server_not_configured".equals(code)) {
            return from(context, R.string.api_error_not_configured_title,
                    R.string.api_error_not_configured_body, Action.OPEN_LAB);
        }
        if (error.isNetworkFailure()) {
            return from(context, R.string.api_error_network_title,
                    R.string.api_error_network_body, Action.RETRY);
        }
        int status = error.getStatusCode();
        if (status == 401) {
            return from(context, R.string.api_error_session_title,
                    R.string.api_error_session_body, Action.SIGN_IN);
        }
        if (status == 403) {
            return from(context, R.string.api_error_forbidden_title,
                    R.string.api_error_forbidden_body, Action.NONE);
        }
        if (status >= 500) {
            return from(context, R.string.api_error_server_title,
                    R.string.api_error_server_body, Action.RETRY);
        }
        // Expected validation and purchase-conflict messages from the backend are useful;
        // don't turn them into a false connectivity or authentication failure.
        if (status >= 400 && status < 500) {
            return new ApiErrorPresentation(context.getString(R.string.api_error_request_title),
                    error.getMessage() == null ? "" : error.getMessage(), Action.NONE);
        }
        return from(context, R.string.api_error_unknown_title,
                R.string.api_error_unknown_body, Action.RETRY);
    }

    /** 401 during login denotes invalid credentials, not an expired saved session. */
    public static String authenticationMessage(Context context, ApiException error) {
        if (error.isUnauthorized()) return context.getString(R.string.api_error_credentials);
        ApiErrorPresentation presentation = describe(context, error);
        return presentation.description.isEmpty() ? presentation.title : presentation.description;
    }

    public static String message(Context context, ApiException error) {
        ApiErrorPresentation presentation = describe(context, error);
        return presentation.description.isEmpty() ? presentation.title : presentation.description;
    }
}
