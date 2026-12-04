package com.simastore.data.api;

public class ApiException extends Exception {
    private final int statusCode;
    private final String errorCode;
    private final boolean networkFailure;

    public ApiException(int statusCode, String errorCode, String message, boolean networkFailure) {
        super(message);
        this.statusCode = statusCode;
        this.errorCode = errorCode;
        this.networkFailure = networkFailure;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public boolean isNetworkFailure() {
        return networkFailure;
    }

    public boolean isUnauthorized() {
        return statusCode == 401;
    }
}
