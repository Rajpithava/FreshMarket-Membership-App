package com.freshmart.app.ui.dashboard;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.freshmart.app.R;
import com.freshmart.app.core.BaseFragment;
import com.freshmart.app.data.mysql.MySqlApiClient;
import com.freshmart.app.data.mysql.MySqlSqlExporter;
import com.freshmart.app.data.repository.DataCallback;
import com.freshmart.app.databinding.FragmentDatabaseViewerBinding;
import com.freshmart.app.di.FreshMartViewModelFactory;
import com.freshmart.app.ui.MainViewModel;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.firebase.FirebaseApp;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Live in-app Firebase Console Connectivity Monitor & Cloud Firestore Explorer.
 * Verifies real server connectivity (Source.SERVER round-trip latency), displays the bound
 * Firebase Project ID and named Firestore Database ID, opens the exact Firebase Console URL,
 * and inspects live collections respecting zero-trust Firestore rules.
 */
public class DatabaseViewerFragment extends BaseFragment<FragmentDatabaseViewerBinding> {

    private static final String[] COLLECTIONS = {
            "products", "categories", "users", "subscriptions", "carts",
            "orders", "payments", "loyalty", "membershipPlans", "coupons",
            "familyMembers", "reviews", "notifications"
    };

    private static final Set<String> OWNER_DOC_COLLECTIONS = Set.of(
            "users", "subscriptions", "carts", "loyalty"
    );

    private static final Set<String> OWNER_QUERY_COLLECTIONS = Set.of(
            "orders", "payments", "familyMembers", "notifications"
    );

    private MainViewModel viewModel;
    private String selectedCollection = "products";
    private boolean isAdmin = false;
    private String lastPingSummary = "Testing server connection…";
    private final SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US);

    @NonNull
    @Override
    protected FragmentDatabaseViewerBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentDatabaseViewerBinding.inflate(inflater, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity(), new FreshMartViewModelFactory(appContainer()))
                .get(MainViewModel.class);

        binding.btnDbBack.setOnClickListener(v -> navController().navigateUp());
        binding.btnDbRefresh.setOnClickListener(v -> loadCollection(selectedCollection, true));

        String projectId = resolveProjectId();
        String databaseId = getString(R.string.firestore_database_id);
        String consoleUrl = "https://console.firebase.google.com/project/" + projectId
                + "/firestore/databases/" + databaseId + "/data";

        binding.btnTestConnection.setOnClickListener(v -> runLiveConnectivityPing(projectId, databaseId));

        binding.btnOpenConsole.setOnClickListener(v -> {
            try {
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(consoleUrl));
                startActivity(browserIntent);
            } catch (Exception e) {
                copyConsoleUrl(consoleUrl);
                showSnackbar("No browser available — copied Firebase Console link instead.");
            }
        });

        binding.btnCopyConsoleUrl.setOnClickListener(v -> copyConsoleUrl(consoleUrl));

        // MySQL 8.0 Live Export & REST API Connector
        String savedMySqlUrl = appContainer().getPrefs().getMySqlApiUrl();
        if (!savedMySqlUrl.isBlank()) {
            binding.etMySqlApiUrl.setText(savedMySqlUrl);
        }
        binding.btnExportMySqlDump.setOnClickListener(v -> exportLiveDatabaseToMySql());
        binding.btnTestMySqlApi.setOnClickListener(v -> testMySqlApiConnection());

        setupCollectionChips();

        viewModel.getIsAdmin().observe(getViewLifecycleOwner(), admin -> {
            isAdmin = Boolean.TRUE.equals(admin);
            updateHeaderInfo(projectId, databaseId);
            loadCollection(selectedCollection, false);
        });

        updateHeaderInfo(projectId, databaseId);
        runLiveConnectivityPing(projectId, databaseId);
        loadCollection(selectedCollection, true);
    }

    private void exportLiveDatabaseToMySql() {
        if (binding == null) return;
        binding.btnExportMySqlDump.setEnabled(false);
        binding.tvMySqlStatus.setText("Generating MySQL 8.0 dump (freshmart_mysql_dump.sql) from live records…");
        binding.tvMySqlStatus.setTextColor(requireContext().getColor(R.color.fm_primary));

        MySqlSqlExporter.exportLiveDatabaseToSql(
                requireContext().getApplicationContext(),
                appContainer().getFirestore(),
                appContainer().getFirebaseAuth(),
                appContainer().getExecutorService(),
                isAdmin,
                new DataCallback<>() {
                    @Override
                    public void onSuccess(MySqlSqlExporter.ExportResult result) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> {
                            if (binding == null) return;
                            binding.btnExportMySqlDump.setEnabled(true);
                            binding.tvMySqlStatus.setText("Exported " + result.totalRows
                                    + " MySQL record(s) to " + result.fileName
                                    + ". Ready to import in phpMyAdmin or MySQL Workbench.");
                            binding.tvMySqlStatus.setTextColor(requireContext().getColor(R.color.fm_primary));
                            shareMySqlDump(result);
                        });
                    }

                    @Override
                    public void onError(String error) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> {
                            if (binding == null) return;
                            binding.btnExportMySqlDump.setEnabled(true);
                            binding.tvMySqlStatus.setText("MySQL export failed: " + error);
                            binding.tvMySqlStatus.setTextColor(requireContext().getColor(R.color.fm_error));
                            showSnackbar(error);
                        });
                    }
                }
        );
    }

    private void shareMySqlDump(@NonNull MySqlSqlExporter.ExportResult result) {
        try {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_STREAM, result.fileUri);
            share.putExtra(Intent.EXTRA_SUBJECT, "FreshMart MySQL 8.0 Dump (" + result.fileName + ")");
            share.putExtra(Intent.EXTRA_TEXT, "Import this SQL file into MySQL 8.0 / phpMyAdmin / MySQL Workbench.");
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Share " + result.fileName));
        } catch (Exception e) {
            showSnackbar("Saved " + result.fileName + " (" + result.totalRows + " rows) in app cache.");
        }
    }

    private void testMySqlApiConnection() {
        if (binding == null) return;
        String url = binding.etMySqlApiUrl.getText() != null
                ? binding.etMySqlApiUrl.getText().toString().trim()
                : "";
        appContainer().getPrefs().setMySqlApiUrl(url);
        binding.btnTestMySqlApi.setEnabled(false);
        binding.tvMySqlStatus.setText("Testing MySQL REST API /api/health …");
        binding.tvMySqlStatus.setTextColor(requireContext().getColor(R.color.fm_on_surface_variant));

        MySqlApiClient.testHealth(
                url,
                appContainer().getFirebaseAuth(),
                appContainer().getExecutorService(),
                new DataCallback<>() {
                    @Override
                    public void onSuccess(String summary) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> {
                            if (binding == null) return;
                            binding.btnTestMySqlApi.setEnabled(true);
                            binding.tvMySqlStatus.setText(summary);
                            binding.tvMySqlStatus.setTextColor(requireContext().getColor(R.color.fm_primary));
                            showSnackbar("MySQL API connected!");
                        });
                    }

                    @Override
                    public void onError(String error) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> {
                            if (binding == null) return;
                            binding.btnTestMySqlApi.setEnabled(true);
                            binding.tvMySqlStatus.setText(error);
                            binding.tvMySqlStatus.setTextColor(requireContext().getColor(R.color.fm_error));
                        });
                    }
                }
        );
    }

    private void copyConsoleUrl(@NonNull String consoleUrl) {
        ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Firebase Console URL", consoleUrl));
            showSnackbar("Copied Firebase Console Database URL to clipboard!");
        }
    }

    private String resolveProjectId() {
        try {
            String pid = FirebaseApp.getInstance().getOptions().getProjectId();
            if (pid != null && !pid.isBlank()) return pid;
        } catch (Exception ignored) {
        }
        return "lateral-name-410516";
    }

    private void runLiveConnectivityPing(@NonNull String projectId, @NonNull String databaseId) {
        if (binding == null) return;
        FirebaseUser user = appContainer().getFirebaseAuth().getCurrentUser();
        if (user == null) {
            binding.tvDbHealthBadge.setText("SIGNED OUT");
            binding.tvDbHealthBadge.setBackgroundColor(requireContext().getColor(R.color.fm_error));
            lastPingSummary = "Sign in with Google to connect to Cloud Firestore.";
            updateHeaderInfo(projectId, databaseId);
            return;
        }

        binding.tvDbHealthBadge.setText("PINGING…");
        binding.tvDbHealthBadge.setBackgroundColor(requireContext().getColor(R.color.fm_gold));
        long startMs = System.currentTimeMillis();

        appContainer().getFirestore()
                .collection("users")
                .document(user.getUid())
                .get(Source.SERVER)
                .addOnSuccessListener(doc -> {
                    if (!isAdded() || binding == null) return;
                    long latencyMs = System.currentTimeMillis() - startMs;
                    binding.tvDbHealthBadge.setText("LIVE • " + latencyMs + " ms");
                    binding.tvDbHealthBadge.setBackgroundColor(requireContext().getColor(R.color.fm_primary));
                    lastPingSummary = "Connected to Firebase Server (" + latencyMs + " ms) • Profile synced: "
                            + (doc.exists() ? "Yes" : "Initializing");
                    updateHeaderInfo(projectId, databaseId);
                })
                .addOnFailureListener(e -> {
                    if (!isAdded() || binding == null) return;
                    binding.tvDbHealthBadge.setText("OFFLINE / ERR");
                    binding.tvDbHealthBadge.setBackgroundColor(requireContext().getColor(R.color.fm_error));
                    String reason = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Unable to reach Firebase Server";
                    lastPingSummary = "Server check failed: " + reason;
                    updateHeaderInfo(projectId, databaseId);
                });
    }

    private void updateHeaderInfo(@NonNull String projectId, @NonNull String databaseId) {
        if (binding == null) return;
        FirebaseUser user = appContainer().getFirebaseAuth().getCurrentUser();
        String email = user != null && user.getEmail() != null ? user.getEmail() : "Signed out";
        String uid = user != null ? user.getUid() : "-";
        String role = isAdmin ? "Host / Admin (Full Store Access)" : "Member (Your Data + Store Catalog)";

        binding.tvDbConnectionInfo.setText(
                "Project ID: " + projectId
                        + "\nDatabase ID: " + databaseId
                        + "\nSigned In: " + email
                        + "\nUser UID: " + uid
                        + "\nAccess Scope: " + role
                        + "\nServer Status: " + lastPingSummary
        );
    }

    private void setupCollectionChips() {
        binding.chipGroupCollections.removeAllViews();
        for (int i = 0; i < COLLECTIONS.length; i++) {
            String col = COLLECTIONS[i];
            Chip chip = new Chip(requireContext());
            chip.setId(View.generateViewId());
            chip.setText(col);
            chip.setCheckable(true);
            chip.setChecked(i == 0);
            chip.setOnClickListener(v -> {
                selectedCollection = col;
                loadCollection(col, true);
            });
            binding.chipGroupCollections.addView(chip);
        }
    }

    private void loadCollection(@NonNull String collectionName, boolean preferServer) {
        if (binding == null) return;
        binding.progressDbViewer.setVisibility(View.VISIBLE);
        binding.tvCollectionSummary.setText("Syncing /" + collectionName + " …");
        binding.layoutDbDocuments.removeAllViews();

        FirebaseUser user = appContainer().getFirebaseAuth().getCurrentUser();
        if (user == null) {
            binding.progressDbViewer.setVisibility(View.GONE);
            binding.tvCollectionSummary.setText("Please sign in to inspect Firestore.");
            return;
        }
        String uid = user.getUid();
        FirebaseFirestore db = appContainer().getFirestore();
        Source source = preferServer ? Source.SERVER : Source.DEFAULT;

        if (!isAdmin && OWNER_DOC_COLLECTIONS.contains(collectionName)) {
            db.collection(collectionName).document(uid).get(source)
                    .addOnSuccessListener(doc -> {
                        List<DocumentSnapshot> list = new ArrayList<>();
                        if (doc.exists()) list.add(doc);
                        renderDocuments(collectionName, list, doc.getMetadata().isFromCache());
                    })
                    .addOnFailureListener(e -> {
                        if (preferServer) {
                            loadCollection(collectionName, false);
                        } else {
                            renderError(collectionName, e.getLocalizedMessage());
                        }
                    });
        } else if (!isAdmin && OWNER_QUERY_COLLECTIONS.contains(collectionName)) {
            db.collection(collectionName).whereEqualTo("userId", uid).limit(50).get(source)
                    .addOnSuccessListener(snaps -> renderDocuments(
                            collectionName, snaps.getDocuments(), snaps.getMetadata().isFromCache()))
                    .addOnFailureListener(e -> {
                        if (preferServer) {
                            loadCollection(collectionName, false);
                        } else {
                            renderError(collectionName, e.getLocalizedMessage());
                        }
                    });
        } else {
            db.collection(collectionName).limit(50).get(source)
                    .addOnSuccessListener(snaps -> renderDocuments(
                            collectionName, snaps.getDocuments(), snaps.getMetadata().isFromCache()))
                    .addOnFailureListener(e -> {
                        if (preferServer) {
                            loadCollection(collectionName, false);
                        } else {
                            renderError(collectionName, e.getLocalizedMessage());
                        }
                    });
        }
    }

    private void renderDocuments(@NonNull String collectionName, @NonNull List<DocumentSnapshot> docs, boolean fromCache) {
        if (!isAdded() || binding == null) return;
        binding.progressDbViewer.setVisibility(View.GONE);
        String sourceTag = fromCache ? "Offline Cache" : "Live Server";
        binding.tvCollectionSummary.setText("/" + collectionName + " — " + docs.size() + " doc(s) • " + sourceTag);
        binding.layoutDbDocuments.removeAllViews();

        if (docs.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setPadding(8, 16, 8, 16);
            empty.setText("No documents found in /" + collectionName + " yet.\n"
                    + "Add items to cart, place an order, or tap 'Seed 40 Products' in the Host Control Center.");
            binding.layoutDbDocuments.addView(empty);
            return;
        }

        for (DocumentSnapshot doc : docs) {
            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = 20;
            card.setLayoutParams(lp);
            card.setRadius(24f);
            card.setStrokeWidth(2);

            LinearLayout box = new LinearLayout(requireContext());
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(28, 22, 28, 22);

            TextView tvDocId = new TextView(requireContext());
            tvDocId.setText("Document ID: " + doc.getId());
            tvDocId.setTypeface(Typeface.DEFAULT_BOLD);
            tvDocId.setTextSize(13f);
            tvDocId.setTextColor(requireContext().getColor(R.color.fm_primary));

            TextView tvBody = new TextView(requireContext());
            tvBody.setTypeface(Typeface.MONOSPACE);
            tvBody.setTextSize(11.5f);
            tvBody.setPadding(0, 10, 0, 0);
            tvBody.setText(formatDocumentData(doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)));

            box.addView(tvDocId);
            box.addView(tvBody);
            card.addView(box);
            binding.layoutDbDocuments.addView(card);
        }
    }

    private void renderError(@NonNull String collectionName, @Nullable String msg) {
        if (!isAdded() || binding == null) return;
        binding.progressDbViewer.setVisibility(View.GONE);
        binding.tvCollectionSummary.setText("Could not load /" + collectionName);
        TextView err = new TextView(requireContext());
        err.setText(msg != null ? msg : "Permission denied or network error.");
        err.setTextColor(requireContext().getColor(R.color.fm_error));
        binding.layoutDbDocuments.addView(err);
    }

    private String formatDocumentData(@Nullable Map<String, Object> data) {
        if (data == null || data.isEmpty()) return "{}";
        List<String> keys = new ArrayList<>(data.keySet());
        Collections.sort(keys);
        StringBuilder sb = new StringBuilder();
        for (String key : keys) {
            Object val = data.get(key);
            String rendered;
            if (val instanceof Timestamp ts) {
                rendered = sdf.format(ts.toDate());
            } else if (val instanceof List<?> list) {
                rendered = "[" + list.size() + " item(s)] " + truncate(list.toString(), 110);
            } else {
                rendered = truncate(String.valueOf(val), 110);
            }
            sb.append(key).append(": ").append(rendered).append("\n");
        }
        return sb.toString().trim();
    }

    private String truncate(@NonNull String text, int max) {
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }
}
