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
import com.simastore.data.local.ServerConfigStore;
import com.simastore.data.model.Game;

import java.util.List;

public class StoreFragment extends Fragment {
    private EditText etSearch;
    private TextView btnClearSearch;
    private TextView tvServerStatus;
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
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;
    private int requestToken = 0;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_store, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        apiClient = new ApiClient(requireContext());
        serverConfigStore = new ServerConfigStore(requireContext());

        etSearch = view.findViewById(R.id.etSearch);
        btnClearSearch = view.findViewById(R.id.btnClearSearch);
        tvServerStatus = view.findViewById(R.id.tvServerStatus);
        swipeRefresh = view.findViewById(R.id.swipeRefresh);
        rvGames = view.findViewById(R.id.rvGames);
        progressBar = view.findViewById(R.id.progressBar);
        stateContainer = view.findViewById(R.id.stateContainer);
        tvStateTitle = view.findViewById(R.id.tvStateTitle);
        tvStateBody = view.findViewById(R.id.tvStateBody);
        btnStateAction = view.findViewById(R.id.btnStateAction);

        adapter = new GameAdapter(game -> {
            Intent intent = new Intent(requireContext(), GameDetailActivity.class);
            intent.putExtra(GameDetailActivity.EXTRA_GAME_ID, game.getId());
            startActivity(intent);
        });
        rvGames.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvGames.setAdapter(adapter);

        swipeRefresh.setColorSchemeResources(R.color.sima_blue);
        swipeRefresh.setOnRefreshListener(() -> loadGames(false));

        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                loadGames(true);
                return true;
            }
            return false;
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                boolean hasQuery = s != null && s.length() > 0;
                btnClearSearch.setVisibility(hasQuery ? View.VISIBLE : View.GONE);
                if (pendingSearch != null) {
                    searchHandler.removeCallbacks(pendingSearch);
                }
                pendingSearch = () -> loadGames(false);
                searchHandler.postDelayed(pendingSearch, 300);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));
        loadGames(true);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (pendingSearch != null) {
            searchHandler.removeCallbacks(pendingSearch);
        }
        requestToken++; // Ignore responses targeting the destroyed view.
    }

    public void reloadFromServerChange() {
        if (isAdded() && getView() != null) {
            loadGames(true);
        }
    }

    private void loadGames(boolean showSpinner) {
        updateServerLabel();
        if (!serverConfigStore.isConfigured()) {
            swipeRefresh.setRefreshing(false);
            progressBar.setVisibility(View.GONE);
            rvGames.setVisibility(View.GONE);
            stateContainer.setVisibility(View.VISIBLE);
            tvStateTitle.setText(R.string.server_not_configured_title);
            tvStateBody.setText(R.string.server_not_configured_body);
            btnStateAction.setText(R.string.server_configure_action);
            btnStateAction.setOnClickListener(v ->
                    ServerConfigDialog.show(requireContext(), this::reloadFromServerChange));
            return;
        }

        stateContainer.setVisibility(View.GONE);
        if (showSpinner && !swipeRefresh.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        final int currentToken = ++requestToken;
        String query = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";

        apiClient.getGames(query, new ApiCallback<>() {
            @Override
            public void onSuccess(List<Game> result) {
                if (!isAdded() || getView() == null || currentToken != requestToken) {
                    return;
                }
                progressBar.setVisibility(View.GONE);
                swipeRefresh.setRefreshing(false);
                if (result.isEmpty()) {
                    rvGames.setVisibility(View.GONE);
                    stateContainer.setVisibility(View.VISIBLE);
                    tvStateTitle.setText(R.string.store_empty);
                    tvStateBody.setText("");
                    btnStateAction.setText(R.string.retry);
                    btnStateAction.setOnClickListener(v -> {
                        etSearch.setText("");
                        loadGames(true);
                    });
                } else {
                    stateContainer.setVisibility(View.GONE);
                    rvGames.setVisibility(View.VISIBLE);
                    adapter.submitList(result);
                }
            }

            @Override
            public void onError(ApiException error) {
                if (!isAdded() || getView() == null || currentToken != requestToken) {
                    return;
                }
                progressBar.setVisibility(View.GONE);
                swipeRefresh.setRefreshing(false);
                rvGames.setVisibility(View.GONE);
                stateContainer.setVisibility(View.VISIBLE);
                tvStateTitle.setText(error.getMessage());
                tvStateBody.setText(getString(R.string.network_error, serverConfigStore.getDisplayAddress()));
                btnStateAction.setText(R.string.retry);
                btnStateAction.setOnClickListener(v -> loadGames(true));
            }
        });
    }

    private void updateServerLabel() {
        if (serverConfigStore.isConfigured()) {
            tvServerStatus.setText(serverConfigStore.getDisplayAddress());
        } else {
            tvServerStatus.setText(R.string.server_configure_action);
        }
    }
}
