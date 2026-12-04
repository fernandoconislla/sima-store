package com.simastore.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.simastore.R;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.LicenseSync;
import com.simastore.data.local.PinRepository;
import com.simastore.data.local.ServerConfigStore;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.LibraryItem;

import java.util.List;

/**
 * Online: refresh the purchased-game index and existing encrypted license vault.
 * Offline: search the last synchronized local index; keys still come from M10.
 * The local search query is intentionally vulnerable for the independent M4 lab.
 */
public class LibraryFragment extends Fragment {
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvLibrary;
    private ProgressBar progressBar;
    private LinearLayout stateContainer;
    private TextView tvStateTitle;
    private TextView tvStateBody;
    private MaterialButton btnStateAction;
    private TextInputLayout librarySearchContainer;
    private TextInputEditText etLibrarySearch;
    private TextView tvLibraryOfflineNotice;
    private TextView tvLibrarySearchError;

    private LibraryAdapter adapter;
    private ApiClient apiClient;
    private SessionStore sessionStore;
    private ServerConfigStore serverConfigStore;
    private PinRepository pinRepository;
    private LibraryItem pendingKeyItem;
    private boolean hasLocalSnapshot;
    private int activeSearch;
    private int activeLoad;

    private final ActivityResultLauncher<Intent> loginLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> { if (getView() != null) loadLibrary(true); });

    private final ActivityResultLauncher<Intent> pinVerifyLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && pendingKeyItem != null) {
                    openActivationKey(pendingKeyItem);
                }
                pendingKeyItem = null;
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_library, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        apiClient = new ApiClient(requireContext());
        sessionStore = new SessionStore(requireContext());
        serverConfigStore = new ServerConfigStore(requireContext());
        pinRepository = new PinRepository(requireContext());

        swipeRefresh = view.findViewById(R.id.swipeRefresh);
        rvLibrary = view.findViewById(R.id.rvLibrary);
        progressBar = view.findViewById(R.id.progressBar);
        stateContainer = view.findViewById(R.id.stateContainer);
        tvStateTitle = view.findViewById(R.id.tvStateTitle);
        tvStateBody = view.findViewById(R.id.tvStateBody);
        btnStateAction = view.findViewById(R.id.btnStateAction);
        librarySearchContainer = view.findViewById(R.id.librarySearchContainer);
        etLibrarySearch = view.findViewById(R.id.etLibrarySearch);
        tvLibraryOfflineNotice = view.findViewById(R.id.tvLibraryOfflineNotice);
        tvLibrarySearchError = view.findViewById(R.id.tvLibrarySearchError);

        adapter = new LibraryAdapter(this::handleViewKeyClick);
        rvLibrary.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvLibrary.setAdapter(adapter);

        etLibrarySearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (hasLocalSnapshot) searchLocalLibrary();
            }
            @Override public void afterTextChanged(Editable e) {}
        });

        swipeRefresh.setColorSchemeResources(R.color.sima_blue);
        swipeRefresh.setOnRefreshListener(() -> loadLibrary(false));
        loadLibrary(true);
    }

    public void reloadFromServerChange() {
        if (isAdded() && getView() != null) loadLibrary(true);
    }

    private boolean isCurrent(int request, int userId) {
        return isAdded() && getView() != null && request == activeLoad
                && sessionStore.isLoggedIn() && sessionStore.getUserId() == userId;
    }

    private void handleViewKeyClick(LibraryItem item) {
        int userId = sessionStore.getUserId();
        if (userId <= 0) {
            loginLauncher.launch(new Intent(requireContext(), LoginActivity.class));
            return;
        }
        if (item.getGameId() <= 0) return; // M4 synthetic result has no real license.
        pendingKeyItem = item;
        Intent pinIntent = new Intent(requireContext(), PinActivity.class);
        pinIntent.putExtra(PinActivity.EXTRA_USER_ID, userId);
        pinIntent.putExtra(PinActivity.EXTRA_MODE,
                pinRepository.hasPin(userId) ? PinActivity.MODE_VERIFY : PinActivity.MODE_SETUP);
        pinVerifyLauncher.launch(pinIntent);
    }

    private void openActivationKey(LibraryItem item) {
        Intent intent = new Intent(requireContext(), ActivationKeyActivity.class);
        intent.putExtra(ActivationKeyActivity.EXTRA_GAME_ID, item.getGameId());
        intent.putExtra(ActivationKeyActivity.EXTRA_TITLE, item.getTitle());
        intent.putExtra(ActivationKeyActivity.EXTRA_PLATFORM, item.getPlatform());
        intent.putExtra(ActivationKeyActivity.EXTRA_IMAGE, item.getImage());
        intent.putExtra(ActivationKeyActivity.EXTRA_ORDER_ID, item.getOrderId());
        startActivity(intent);
    }

    private void showState(int title, int body, int action, View.OnClickListener click) {
        rvLibrary.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        tvStateTitle.setText(title);
        tvStateBody.setText(body);
        btnStateAction.setText(action);
        btnStateAction.setOnClickListener(click);
    }

    private void showEmptyState(boolean filtering) {
        rvLibrary.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        tvStateTitle.setText(filtering ? R.string.library_search_empty : R.string.library_empty_title);
        tvStateBody.setText(filtering ? "" : getString(R.string.library_empty_body));
        btnStateAction.setText(R.string.retry);
        btnStateAction.setOnClickListener(v -> loadLibrary(true));
    }

    private void searchLocalLibrary() {
        if (!hasLocalSnapshot || !sessionStore.isLoggedIn()) return;
        int userId = sessionStore.getUserId();
        int searchId = ++activeSearch;
        String query = etLibrarySearch.getText() == null
                ? "" : etLibrarySearch.getText().toString();
        tvLibrarySearchError.setVisibility(View.GONE);
        LicenseSync.search(requireContext(), userId, query, (items, error) -> {
            if (!isAdded() || getView() == null || !sessionStore.isLoggedIn()
                    || sessionStore.getUserId() != userId || searchId != activeSearch) return;
            progressBar.setVisibility(View.GONE);
            if (error != null) {
                adapter.submitList(null);
                rvLibrary.setVisibility(View.GONE);
                stateContainer.setVisibility(View.GONE);
                tvLibrarySearchError.setText(getString(R.string.library_search_failed, error));
                tvLibrarySearchError.setVisibility(View.VISIBLE);
                return;
            }
            if (items == null || items.isEmpty()) {
                adapter.submitList(null);
                showEmptyState(!query.isEmpty());
            } else {
                stateContainer.setVisibility(View.GONE);
                rvLibrary.setVisibility(View.VISIBLE);
                adapter.submitList(items);
            }
        });
    }

    private void showNoCacheError(String message) {
        progressBar.setVisibility(View.GONE);
        rvLibrary.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        tvStateTitle.setText(message);
        tvStateBody.setText("");
        btnStateAction.setText(R.string.retry);
        btnStateAction.setOnClickListener(v -> loadLibrary(true));
    }

    private void loadLibrary(boolean showSpinner) {
        int request = ++activeLoad;
        ++activeSearch;
        hasLocalSnapshot = false;
        tvLibrarySearchError.setVisibility(View.GONE);
        librarySearchContainer.setVisibility(View.GONE);
        tvLibraryOfflineNotice.setVisibility(View.GONE);
        swipeRefresh.setRefreshing(false);

        if (!sessionStore.isLoggedIn()) {
            progressBar.setVisibility(View.GONE);
            showState(R.string.library_guest_title, R.string.library_guest_body, R.string.action_login,
                    v -> loginLauncher.launch(new Intent(requireContext(), LoginActivity.class)));
            return;
        }

        final int userId = sessionStore.getUserId();
        final String token = sessionStore.getToken();
        final boolean serverReady = serverConfigStore.isConfigured();
        if (showSpinner) progressBar.setVisibility(View.VISIBLE);
        stateContainer.setVisibility(View.GONE);

        // M10 encrypted snapshot remains authoritative for offline activation keys.
        // It is only read to bootstrap/repair the separate metadata index on upgrades.
        LicenseSync.load(requireContext(), userId, items -> {
            if (!isCurrent(request, userId)) return;
            if (items != null) {
                hasLocalSnapshot = true;
                librarySearchContainer.setVisibility(View.VISIBLE);
                tvLibraryOfflineNotice.setVisibility(View.VISIBLE);
                progressBar.setVisibility(View.GONE);
                searchLocalLibrary();
            } else if (!serverReady) {
                showNoCacheError(getString(R.string.server_not_configured_title));
            }
        });

        if (!serverReady) {
            // Users with a synchronized vault can browse it without server configuration.
            return;
        }

        apiClient.getLibrary(token, new ApiCallback<>() {
            @Override public void onSuccess(List<LibraryItem> result) {
                if (!isCurrent(request, userId)) return;
                swipeRefresh.setRefreshing(false);
                LicenseSync.save(requireContext(), userId, result, success -> {
                    if (!isCurrent(request, userId)) return;
                    progressBar.setVisibility(View.GONE);
                    if (!success) {
                        if (!hasLocalSnapshot) showNoCacheError(getString(R.string.m10_cache_save_failed));
                        return;
                    }
                    hasLocalSnapshot = true;
                    librarySearchContainer.setVisibility(View.VISIBLE);
                    tvLibraryOfflineNotice.setVisibility(View.GONE);
                    searchLocalLibrary();
                });
            }

            @Override public void onError(ApiException error) {
                if (!isCurrent(request, userId)) return;
                swipeRefresh.setRefreshing(false);
                progressBar.setVisibility(View.GONE);
                if (error.isUnauthorized()) {
                    sessionStore.clear();
                    ++activeLoad;
                    ++activeSearch;
                    hasLocalSnapshot = false;
                    librarySearchContainer.setVisibility(View.GONE);
                    tvLibraryOfflineNotice.setVisibility(View.GONE);
                    showState(R.string.session_expired, R.string.library_guest_body,
                            R.string.action_login, v -> loginLauncher.launch(
                                    new Intent(requireContext(), LoginActivity.class)));
                } else if (!hasLocalSnapshot) {
                    // The local read may still be running: it can display the cache later.
                    showNoCacheError(error.getMessage());
                } else {
                    tvLibraryOfflineNotice.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    @Override public void onDestroyView() {
        ++activeLoad;
        ++activeSearch;
        super.onDestroyView();
    }
}
