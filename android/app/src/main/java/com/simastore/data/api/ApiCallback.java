package com.simastore.data.api;

public interface ApiCallback<T> {
    void onSuccess(T result);

    void onError(ApiException error);
}
