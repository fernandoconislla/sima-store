package com.simastore.data.model;

public class AuthToken {
    private final String token;
    private final String tokenType;
    private final int expiresIn;

    public AuthToken(String token, String tokenType, int expiresIn) {
        this.token = token;
        this.tokenType = tokenType;
        this.expiresIn = expiresIn;
    }

    public String getToken() {
        return token;
    }

    public String getTokenType() {
        return tokenType;
    }

    public int getExpiresIn() {
        return expiresIn;
    }
}
