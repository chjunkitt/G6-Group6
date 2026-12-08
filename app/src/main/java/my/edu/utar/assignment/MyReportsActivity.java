
package my.edu.utar.assignment;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.List;

public class MyReportsActivity extends AppCompatActivity {

    // RecyclerView
    private RecyclerView rvMyReports;
    private FacilityReportAdapter reportAdapter;

    // Filter
    private ChipGroup reportFilterGroup;
    private TextView tvReportCount;

    // Loading, Empty and Error States
    private View layoutReportsLoading;
    private View layoutEmptyReports;
    private View layoutReportsError;

    private TextView tvEmptyTitle;
    private TextView tvEmptyDescription;
    private TextView tvReportsError;

    private Button btnEmptyAction;
    private Button btnRetryReports;

    private View btnRefreshReports;

    // Bottom Navigation
    private View navHome;
    private View navReports;
    private View navProfile;

    // Firebase
    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;

    private ListenerRegistration reportListener;

    // Report Data
    private final List<FacilityReport> allReports =
            new ArrayList<>();

    private String selectedFilter = "all";

    private boolean reportsLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_my_reports);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main),
                (v, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    v.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            systemBars.bottom
                    );

                    return insets;
                });

        firebaseAuth = FirebaseAuth.getInstance();

        firestore = FirebaseFirestore.getInstance();

        if (firebaseAuth.getCurrentUser() == null) {

            openLoginPage();

            return;
        }

        initializeViews();

        setupRecyclerView();

        setupFilters();

        setupClickListeners();

        setupBottomNavigation();
    }

    // =========================
    // INITIALIZE VIEWS
    // =========================

    private void initializeViews() {

        rvMyReports =
                findViewById(R.id.rvMyReports);

        reportFilterGroup =
                findViewById(R.id.reportFilterGroup);

        tvReportCount =
                findViewById(R.id.tvReportCount);

        layoutReportsLoading =
                findViewById(R.id.layoutReportsLoading);

        layoutEmptyReports =
                findViewById(R.id.layoutEmptyReports);

        layoutReportsError =
                findViewById(R.id.layoutReportsError);

        tvEmptyTitle =
                findViewById(R.id.tvEmptyTitle);

        tvEmptyDescription =
                findViewById(R.id.tvEmptyDescription);

        tvReportsError =
                findViewById(R.id.tvReportsError);

        btnEmptyAction =
                findViewById(R.id.btnEmptyAction);

        btnRetryReports =
                findViewById(R.id.btnRetryReports);

        btnRefreshReports =
                findViewById(R.id.btnRefreshReports);

        navHome = findViewById(R.id.navHome);

        navReports = findViewById(R.id.navReports);

        navProfile = findViewById(R.id.navProfile);
    }

    // =========================
    // RECYCLER VIEW
    // =========================

    private void setupRecyclerView() {

        rvMyReports.setLayoutManager(
                new LinearLayoutManager(this)
        );

        rvMyReports.setHasFixedSize(false);

        reportAdapter = new FacilityReportAdapter(
                this,
                report -> openReportDetails(report)
        );

        rvMyReports.setAdapter(reportAdapter);
    }

    // =========================
    // STATUS FILTER
    // =========================

    private void setupFilters() {

        reportFilterGroup.check(R.id.chipAll);

        reportFilterGroup.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {

                    if (checkedIds.isEmpty()) {
                        return;
                    }

                    int checkedId = checkedIds.get(0);

                    if (checkedId == R.id.chipPending) {

                        selectedFilter = "pending";

                    } else if (
                            checkedId == R.id.chipInProgress
                    ) {

                        selectedFilter = "in_progress";

                    } else if (
                            checkedId == R.id.chipResolved
                    ) {

                        selectedFilter = "resolved";

                    } else if (checkedId == R.id.chipCancelled) {
                        selectedFilter = "cancelled";

                    } else {

                        selectedFilter = "all";
                    }

                    if (reportsLoaded) {

                        applyFilter();
                    }
                });
    }

    // =========================
    // BUTTON FUNCTIONS
    // =========================

    private void setupClickListeners() {

        btnRefreshReports.setOnClickListener(
                v -> refreshReports()
        );

        btnRetryReports.setOnClickListener(
                v -> startReportListener()
        );

        btnEmptyAction.setOnClickListener(v -> {

            if ("all".equals(selectedFilter)) {

                openReportIssue();

            } else {

                reportFilterGroup.check(R.id.chipAll);
            }
        });

        navHome.setOnClickListener(
                v -> openHomePage()
        );

        navReports.setOnClickListener(
                v -> rvMyReports.smoothScrollToPosition(0)
        );

        navProfile.setOnClickListener(v -> {

            startActivity(new Intent(this, ProfileActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        });
    }

    // =========================
    // FIRESTORE REAL-TIME LISTENER
    // =========================

    private void startReportListener() {

        FirebaseUser currentUser =
                firebaseAuth.getCurrentUser();

        if (currentUser == null) {

            openLoginPage();

            return;
        }

        stopReportListener();

        showLoadingState();

        String userId = currentUser.getUid();

        reportListener = firestore
                .collection("reports")
                .whereEqualTo("userId", userId)
                .addSnapshotListener((snapshots, error) -> {

                    if (error != null) {

                        showErrorState(
                                "Unable to load reports. Please try again."
                        );

                        return;
                    }

                    if (snapshots == null) {
                        return;
                    }

                    allReports.clear();

                    // Convert Firestore Documents
                    for (DocumentSnapshot document
                            : snapshots.getDocuments()) {

                        FacilityReport report =
                                FacilityReport.fromDocument(
                                        document
                                );

                        allReports.add(report);
                    }

                    // Sort newest reports first
                    allReports.sort((report1, report2) ->

                            Long.compare(
                                    report2.getCreatedAtMillis(),
                                    report1.getCreatedAtMillis()
                            )
                    );

                    reportsLoaded = true;

                    applyFilter();
                });
    }

    // =========================
    // APPLY FILTER
    // =========================

    private void applyFilter() {

        List<FacilityReport> filteredReports =
                new ArrayList<>();

        for (FacilityReport report : allReports) {

            if ("all".equals(selectedFilter)
                    || selectedFilter.equals(
                    report.getStatus()
            )) {

                filteredReports.add(report);
            }
        }

        reportAdapter.setReports(filteredReports);

        int count = filteredReports.size();

        tvReportCount.setText(
                count + (count == 1 ? " Report" : " Reports")
        );

        if (filteredReports.isEmpty()) {

            showEmptyState();

        } else {

            showReportsState();
        }
    }

    // =========================
    // MANUAL REFRESH
    // =========================

    private void refreshReports() {
        if(!OfflineAccess.online(this)){startReportListener();showMessage("You are offline. Showing cached reports.");return;}

        FirebaseUser currentUser =
                firebaseAuth.getCurrentUser();

        if (currentUser == null) {

            openLoginPage();

            return;
        }

        btnRefreshReports.setEnabled(false);

        firestore.collection("reports")
                .whereEqualTo(
                        "userId",
                        currentUser.getUid()
                )
                .get(Source.SERVER)
                .addOnSuccessListener(this, snapshots -> {

                    btnRefreshReports.setEnabled(true);

                    startReportListener();

                    showMessage("Reports refreshed");
                })
                .addOnFailureListener(this, e -> {

                    btnRefreshReports.setEnabled(true);

                    showMessage(
                            "Unable to refresh reports"
                    );
                });
    }

    // =========================
    // DISPLAY STATES
    // =========================

    private void showLoadingState() {

        reportsLoaded = false;

        layoutReportsLoading.setVisibility(View.VISIBLE);

        rvMyReports.setVisibility(View.GONE);

        layoutEmptyReports.setVisibility(View.GONE);

        layoutReportsError.setVisibility(View.GONE);

        tvReportCount.setText("Loading reports...");
    }

    private void showReportsState() {

        layoutReportsLoading.setVisibility(View.GONE);

        rvMyReports.setVisibility(View.VISIBLE);

        layoutEmptyReports.setVisibility(View.GONE);

        layoutReportsError.setVisibility(View.GONE);
    }

    private void showEmptyState() {

        layoutReportsLoading.setVisibility(View.GONE);

        rvMyReports.setVisibility(View.GONE);

        layoutReportsError.setVisibility(View.GONE);

        layoutEmptyReports.setVisibility(View.VISIBLE);

        switch (selectedFilter) {

            case "pending":

                tvEmptyTitle.setText(
                        "No Pending Reports"
                );

                break;

            case "in_progress":

                tvEmptyTitle.setText(
                        "No Reports In Progress"
                );

                break;

            case "cancelled":
                tvEmptyTitle.setText("No Cancelled Reports");
                break;

            case "resolved":

                tvEmptyTitle.setText(
                        "No Resolved Reports"
                );

                break;

            default:

                tvEmptyTitle.setText(
                        "No Reports Yet"
                );

                break;
        }

        if ("all".equals(selectedFilter)) {

            tvEmptyDescription.setText(
                    "You haven't submitted any facility reports yet."
            );

            btnEmptyAction.setText("Report an Issue");

        } else {

            tvEmptyDescription.setText(
                    "There are no reports matching the selected status."
            );

            btnEmptyAction.setText("View All Reports");
        }
    }

    private void showErrorState(String message) {

        reportsLoaded = false;

        layoutReportsLoading.setVisibility(View.GONE);

        rvMyReports.setVisibility(View.GONE);

        layoutEmptyReports.setVisibility(View.GONE);

        layoutReportsError.setVisibility(View.VISIBLE);

        tvReportsError.setText(message);

        tvReportCount.setText("-- Reports");
    }

    // =========================
    // BOTTOM NAVIGATION COLOURS
    // =========================

    private void setupBottomNavigation() {

        int selectedColor = ContextCompat.getColor(
                this,
                R.color.primary_blue
        );

        int normalColor = ContextCompat.getColor(
                this,
                R.color.text_secondary
        );

        ImageView iconHome =
                findViewById(R.id.iconHome);

        ImageView iconReports =
                findViewById(R.id.iconReports);

        ImageView iconProfile =
                findViewById(R.id.iconProfile);

        TextView textHome =
                findViewById(R.id.textHome);

        TextView textReports =
                findViewById(R.id.textReports);

        TextView textProfile =
                findViewById(R.id.textProfile);

        iconHome.setColorFilter(normalColor);

        iconReports.setColorFilter(selectedColor);

        iconProfile.setColorFilter(normalColor);

        textHome.setTextColor(normalColor);

        textReports.setTextColor(selectedColor);

        textProfile.setTextColor(normalColor);
    }

    // =========================
    // PAGE NAVIGATION
    // =========================

    private void openHomePage() {

        Intent intent = new Intent(
                this,
                MainActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        startActivity(intent);

        finish();
    }

    private void openReportIssue() {

        Intent intent = new Intent(
                this,
                ReportIssueActivity.class
        );

        startActivity(intent);
    }


    private void openReportDetails(
            FacilityReport report
    ) {

        Intent intent = new Intent(
                MyReportsActivity.this,
                ReportDetailsActivity.class
        );

        intent.putExtra(
                ReportDetailsActivity.EXTRA_REPORT_ID,
                report.getReportId()
        );

        startActivity(intent);
    }


    private void openLoginPage() {

        Intent intent = new Intent(
                this,
                RoleSelectionActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    // =========================
    // ACTIVITY LIFECYCLE
    // =========================

    @Override
    protected void onStart() {

        super.onStart();

        if (firebaseAuth.getCurrentUser() == null) {

            return;
        }

        startReportListener();
    }

    @Override
    protected void onStop() {

        stopReportListener();

        super.onStop();
    }

    private void stopReportListener() {

        if (reportListener != null) {

            reportListener.remove();

            reportListener = null;
        }
    }

    // =========================
    // TOAST MESSAGE
    // =========================

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}
