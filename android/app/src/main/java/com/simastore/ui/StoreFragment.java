package com.simastore.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.simastore.R;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.CatalogCacheAsync;
import com.simastore.data.local.CatalogConnectionState;
import com.simastore.data.local.ServerConfigStore;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.Game;
import com.simastore.util.AppLogger;

import java.util.List;

/**
 * Online-first Store, offline SQLite fallback. Only local search is
 * intentionally injectable (M4). No Library PIN checks or license data here.
 */
public class StoreFragment extends Fragment {
    private EditText etSearch;
    private TextView btnClearSearch;
    private LinearLayout offlineNotice;
    private MaterialButton btnRetryConnection;
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvGames;
    private ProgressBar progressBar;
    private LinearLayout stateContainer;
    private TextView tvStateTitle;
    private TextView tvStateBody;
    private MaterialButton btnStateAction;

    private GameAdapter adapter;
    private ApiClient apiClient;
    private ServerConfigStore serverConfigStore;
    private CatalogConnectionState networkState;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;
    private int requestToken;
    private boolean offlineMode;
    private String lastSessionIdentity;
    private boolean firstResume = true;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_store, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        apiClient = new ApiClient(requireContext());
        serverConfigStore = new ServerConfigStore(requireContext());
        networkState = new CatalogConnectionState(requireContext());
        lastSessionIdentity = currentSessionIdentity();
        offlineMode = networkState.isOffline();
        etSearch = view.findViewById(R.id.etSearch);
        btnClearSearch = view.findViewById(R.id.btnClearSearch);
        offlineNotice = view.findViewById(R.id.storeOfflineNotice);
        btnRetryConnection = view.findViewById(R.id.btnRetryConnection);
        swipeRefresh = view.findViewById(R.id.swipeRefresh);
        rvGames = view.findViewById(R.id.rvGames);
        progressBar = view.findViewById(R.id.progressBar);
        stateContainer = view.findViewById(R.id.stateContainer);
        tvStateTitle = view.findViewById(R.id.tvStateTitle);
        tvStateBody = view.findViewById(R.id.tvStateBody);
        btnStateAction = view.findViewById(R.id.btnStateAction);
        btnRetryConnection.setOnClickListener(v -> {
            if (networkState.isManuallyOffline()) {
                ((MainActivity) requireActivity()).showLabSettings();
            } else connectAndLoad(true);
        });

        adapter = new GameAdapter(game -> {
            Intent intent = new Intent(requireContext(), GameDetailActivity.class);
            intent.putExtra(GameDetailActivity.EXTRA_GAME_ID, game.getId());
            startActivity(intent);
        });
        rvGames.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvGames.setAdapter(adapter);
        swipeRefresh.setColorSchemeResources(R.color.sima_blue);
        swipeRefresh.setOnRefreshListener(() -> connectAndLoad(false));

        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                loadGames(true);
                return true;
            }
            return false;
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                btnClearSearch.setVisibility(s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
                if (pendingSearch != null) searchHandler.removeCallbacks(pendingSearch);
                pendingSearch = () -> loadGames(false);
                searchHandler.postDelayed(pendingSearch, 300);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));
        // Always try server on entry, even if the prior launch was offline.
        connectAndLoad(true);
    }

    // Refresh ownership after logging in/out and when coming back from checkout.
    @Override public void onResume() {
        super.onResume();
        if (firstResume) {
            firstResume = false;
            return;
        }
        if (apiClient != null && getView() != null) {
            lastSessionIdentity = currentSessionIdentity();
            connectAndLoad(false);
        }
    }

    private String currentSessionIdentity() {
        SessionStore session = new SessionStore(requireContext());
        return session.isLoggedIn()
                ? session.getUserId() + ":" + session.getToken() : "guest";
    }

    @Override public void onDestroyView() {
        if (pendingSearch != null) searchHandler.removeCallbacks(pendingSearch);
        requestToken++;
        super.onDestroyView();
    }

    public void reloadFromServerChange() {
        if (isAdded() && getView() != null) connectAndLoad(true);
    }

    private boolean isCurrent(int request) {
        return isAdded() && getView() != null && request == requestToken;
    }

    private void showOffline(boolean offline) {
        offlineMode = offline;
        networkState.setOffline(offline);
        offlineNotice.setVisibility(offline ? View.VISIBLE : View.GONE);
        btnRetryConnection.setText(networkState.isManuallyOffline()
                ? R.string.nav_lab : R.string.store_retry_connection);
    }

    private void connectAndLoad(boolean showSpinner) {
        // A complete unfiltered snapshot is required for reliable offline
        // search; a filtered response must never replace the full cache.
        int request = ++requestToken;
        if (showSpinner && !swipeRefresh.isRefreshing()) progressBar.setVisibility(View.VISIBLE);
        if (networkState.isManuallyOffline() || !serverConfigStore.isConfigured()) {
            showOffline(true);
            searchLocal(request, getQuery());
            return;
        }
        apiClient.getGames("", new ApiCallback<>() {
            @Override public void onSuccess(List<Game> completeCatalog) {
                if (!isCurrent(request)) return;
                if (networkState.isManuallyOffline()) {
                    showOffline(true);
                    searchLocal(request, getQuery());
                    return;
                }
                showOffline(false);
                AppLogger.logCatalog(completeCatalog);
                // Save full catalog first, then use the server for the current
                // search. Full-cache persistence never depends on the query.
                CatalogCacheAsync.save(requireContext().getApplicationContext(),
                        completeCatalog, (saved, cacheError) -> {
                    if (!isCurrent(request)) return;
                    if (cacheError != null) {
                        android.util.Log.w("SIMA_STORE", "Catalog cache write failed",
                                cacheError);
                    }
                    String query = getQuery();
                    if (query.isEmpty()) render(completeCatalog, false);
                    else loadOnlineSearch(request, query);
                    // Persist covers for all returned games, not just visible rows.
                    GameCoverLoader.prefetchGames(requireContext(), completeCatalog);
                });
            }
            @Override public void onError(ApiException error) {
                if (!isCurrent(request)) return;
                if (shouldFallback(error)) {
                    showOffline(true);
                    searchLocal(request, getQuery());
                } else {
                    showApiError(error);
                }
            }
        });
    }

    private void loadGames(boolean showSpinner) {
        int request = ++requestToken;
        if (showSpinner && !swipeRefresh.isRefreshing()) progressBar.setVisibility(View.VISIBLE);
        if (networkState.isManuallyOffline() || offlineMode || !serverConfigStore.isConfigured()) {
            showOffline(true);
            searchLocal(request, getQuery());
        } else {
            loadOnlineSearch(request, getQuery());
        }
    }

    private String getQuery() {
        return etSearch.getText() == null ? "" : etSearch.getText().toString();
    }

    private void loadOnlineSearch(int request, String query) {
        apiClient.getGames(query, new ApiCallback<>() {
            @Override public void onSuccess(List<Game> result) {
                if (!isCurrent(request)) return;
                if (networkState.isManuallyOffline()) {
                    showOffline(true);
                    searchLocal(request, getQuery());
                    return;
                }
                showOffline(false);
                AppLogger.logSearchResultCount(result.size(), false);
                render(result, false);
            }
            @Override public void onError(ApiException error) {
                if (!isCurrent(request)) return;
                if (shouldFallback(error)) {
                    showOffline(true);
                    searchLocal(request, query);
                } else {
                    showApiError(error);
                }
            }
        });
    }

    private boolean shouldFallback(ApiException error) {
        return error.isNetworkFailure() || error.getStatusCode() >= 500;
    }

    private void searchLocal(int request, String query) {
        CatalogCacheAsync.search(requireContext().getApplicationContext(), query,
                (games, error) -> {
            if (!isCurrent(request)) return;
            if (error != null) {
                progressBar.setVisibility(View.GONE);
                swipeRefresh.setRefreshing(false);
                rvGames.setVisibility(View.GONE);
                stateContainer.setVisibility(View.VISIBLE);
                btnStateAction.setVisibility(View.VISIBLE);
                tvStateTitle.setText(R.string.store_local_search_error);
                tvStateBody.setText(R.string.api_error_local_search_body);
                btnStateAction.setText(R.string.retry);
                btnStateAction.setOnClickListener(v -> connectAndLoad(true));
            } else {
                AppLogger.logSearchResultCount(games.size(), true);
                render(games, true);
            }
        });
    }

    private void render(List<Game> games, boolean offline) {
        progressBar.setVisibility(View.GONE);
        swipeRefresh.setRefreshing(false);
        if (games == null || games.isEmpty()) {
            adapter.submitList(null);
            rvGames.setVisibility(View.GONE);
            stateContainer.setVisibility(View.VISIBLE);
            btnStateAction.setVisibility(View.VISIBLE);
            tvStateTitle.setText(offline
                    ? (getQuery().isEmpty() ? R.string.store_no_saved_catalog
                            : R.string.store_empty)
                    : R.string.store_empty);
            tvStateBody.setText(offline && getQuery().isEmpty()
                    ? getString(R.string.store_connect_to_sync) : "");
            btnStateAction.setText(R.string.retry);
            btnStateAction.setOnClickListener(v -> {
                if (networkState.isManuallyOffline()) {
                    ((MainActivity) requireActivity()).showLabSettings();
                } else connectAndLoad(true);
            });
        } else {
            stateContainer.setVisibility(View.GONE);
            rvGames.setVisibility(View.VISIBLE);
            adapter.submitList(games);
        }
    }

    private void showApiError(ApiException error) {
        progressBar.setVisibility(View.GONE);
        swipeRefresh.setRefreshing(false);
        rvGames.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        ApiErrorPresentation presentation = ApiErrorPresentation.describe(requireContext(), error);
        tvStateTitle.setText(presentation.title);
        tvStateBody.setText(presentation.description);
        btnStateAction.setVisibility(presentation.action == ApiErrorPresentation.Action.NONE
                ? View.GONE : View.VISIBLE);
        switch (presentation.action) {
            case SIGN_IN:
                btnStateAction.setText(R.string.action_login);
                btnStateAction.setOnClickListener(v ->
                        startActivity(new Intent(requireContext(), LoginActivity.class)));
                break;
            case OPEN_LAB:
                btnStateAction.setText(R.string.nav_lab);
                btnStateAction.setOnClickListener(v ->
                        ((MainActivity) requireActivity()).showLabSettings());
                break;
            case RETRY:
                btnStateAction.setText(R.string.store_retry_connection);
                btnStateAction.setOnClickListener(v -> connectAndLoad(true));
                break;
            case NONE:
                btnStateAction.setOnClickListener(null);
                break;
        }
    }


}
