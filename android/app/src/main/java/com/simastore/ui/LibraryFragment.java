package com.simastore.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.simastore.data.local.CatalogConnectionState;
import com.simastore.data.local.LicenseSync;
import com.simastore.data.local.ServerConfigStore;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.LibraryItem;

import java.util.List;

/**
 * Online: refresh the purchased-game index and existing encrypted license vault.
 * Offline: display the last synchronized local encrypted vault; keys still come from M10.
 * The independent M4 SQL injection laboratory remains in Store's offline search.
 */
public class LibraryFragment extends Fragment {
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvLibrary;
    private ProgressBar progressBar;
    private LinearLayout stateContainer;
    private TextView tvStateTitle;
    private TextView tvStateBody;
    private MaterialButton btnStateAction;
    private TextView tvLibraryOfflineNotice;

    private LibraryAdapter adapter;
    private ApiClient apiClient;
    private SessionStore sessionStore;
    private ServerConfigStore serverConfigStore;
    private boolean hasLocalSnapshot;
    private int activeLoad;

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

        swipeRefresh = view.findViewById(R.id.swipeRefresh);
        rvLibrary = view.findViewById(R.id.rvLibrary);
        progressBar = view.findViewById(R.id.progressBar);
        stateContainer = view.findViewById(R.id.stateContainer);
        tvStateTitle = view.findViewById(R.id.tvStateTitle);
        tvStateBody = view.findViewById(R.id.tvStateBody);
        btnStateAction = view.findViewById(R.id.btnStateAction);
        tvLibraryOfflineNotice = view.findViewById(R.id.tvLibraryOfflineNotice);

        adapter = new LibraryAdapter(this::handleViewKeyClick);
        rvLibrary.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvLibrary.setAdapter(adapter);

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
        // Only ProtectedLibraryActivity hosts this Fragment in normal navigation.
        // Its entry point requires session but deliberately skips PIN (M8.2).
        if (!sessionStore.isLoggedIn() || item.getGameId() <= 0) return;
        if (!(requireActivity() instanceof ProtectedLibraryActivity)) return;
        ((ProtectedLibraryActivity) requireActivity()).openPurchasedKey(item);
    }

    private void showState(int title, int body, int action, View.OnClickListener click) {
        rvLibrary.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        tvStateTitle.setText(title);
        tvStateBody.setText(body);
        btnStateAction.setText(action);
        btnStateAction.setOnClickListener(click);
    }

    private void displayLibrary(List<LibraryItem> items) {
        progressBar.setVisibility(View.GONE);
        if (items == null || items.isEmpty()) {
            adapter.submitList(null);
            showState(R.string.library_empty_title, R.string.library_empty_body,
                    R.string.retry, v -> loadLibrary(true));
        } else {
            stateContainer.setVisibility(View.GONE);
            rvLibrary.setVisibility(View.VISIBLE);
            adapter.submitList(items);
        }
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
        hasLocalSnapshot = false;
        tvLibraryOfflineNotice.setVisibility(View.GONE);
        swipeRefresh.setRefreshing(false);

        if (!sessionStore.isLoggedIn()) {
            progressBar.setVisibility(View.GONE);
            // No login prompt or guest library inside the protected Activity.
            requireActivity().finish();
            return;
        }

        final int userId = sessionStore.getUserId();
        final String token = sessionStore.getToken();
        final boolean serverReady = serverConfigStore.isConfigured()
                && !new CatalogConnectionState(requireContext()).isManuallyOffline();
        if (showSpinner) progressBar.setVisibility(View.VISIBLE);
        stateContainer.setVisibility(View.GONE);

        // M10 encrypted snapshot remains authoritative for offline activation keys.
        // It is only read to bootstrap/repair the separate metadata index on upgrades.
        LicenseSync.load(requireContext(), userId, items -> {
            if (!isCurrent(request, userId)) return;
            if (items != null) {
                hasLocalSnapshot = true;
                tvLibraryOfflineNotice.setVisibility(View.VISIBLE);
                displayLibrary(items);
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
                GameCoverLoader.prefetchLibrary(requireContext(), result);
                LicenseSync.save(requireContext(), userId, result, success -> {
                    if (!isCurrent(request, userId)) return;
                    progressBar.setVisibility(View.GONE);
                    if (!success) {
                        if (!hasLocalSnapshot) showNoCacheError(getString(R.string.m10_cache_save_failed));
                        return;
                    }
                    // Display the exact persisted snapshot, with stable licenseSlot
                    // indices assigned by EncryptedLicenseStore.read(). API models
                    // have licenseSlot=-1 and must never be passed to View key.
                    LicenseSync.load(requireContext(), userId, persisted -> {
                        if (!isCurrent(request, userId)) return;
                        if (persisted == null) {
                            showNoCacheError(getString(R.string.m10_cache_save_failed));
                            return;
                        }
                        hasLocalSnapshot = true;
                        tvLibraryOfflineNotice.setVisibility(View.GONE);
                        displayLibrary(persisted);
                    });
                });
            }

            @Override public void onError(ApiException error) {
                if (!isCurrent(request, userId)) return;
                swipeRefresh.setRefreshing(false);
                progressBar.setVisibility(View.GONE);
                if (error.isUnauthorized()) {
                    sessionStore.clear();
                    ++activeLoad;
                    hasLocalSnapshot = false;
                    tvLibraryOfflineNotice.setVisibility(View.GONE);
                    // End the protected session on invalid JWT; do not reveal
                    // the previous user's local cached library under a new login.
                    requireActivity().finish();
                } else if (!hasLocalSnapshot) {
                    // The local read may still be running: it can display the cache later.
                    showNoCacheError(ApiErrorPresentation.message(requireContext(), error));
                } else {
                    tvLibraryOfflineNotice.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    @Override public void onDestroyView() {
        ++activeLoad;
        super.onDestroyView();
    }
}
