
package my.edu.utar.assignment;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;



public class MainActivity extends AppCompatActivity {
    private ChatBadge chatBadge;


    // Home Components
    private TextView tvWelcome;




    private View btnReportIssue;
    private View btnMyReports;

    // Bottom Navigation
    private View navHome;
    private View navReports;
    private View navProfile;

    // Firebase
    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;

    // Real-time Listener


    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);
        if(!OfflineAccess.online(this)) android.widget.Toast.makeText(this,"You are offline. Showing saved data.",android.widget.Toast.LENGTH_LONG).show();

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_main);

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

        initializeViews();

        setupClickListeners();
        chatBadge=new ChatBadge(this,false);
    }

    // =========================
    // INITIALIZE VIEWS
    // =========================

    private void initializeViews() {

        tvWelcome = findViewById(R.id.tvWelcome);







        btnReportIssue =
                findViewById(R.id.btnReportIssue);

        btnMyReports =
                findViewById(R.id.btnMyReports);

        navHome = findViewById(R.id.navHome);

        navReports = findViewById(R.id.navReports);

        navProfile = findViewById(R.id.navProfile);
    }

    // =========================
    // BUTTON FUNCTIONS
    // =========================

    private void setupClickListeners() {

        btnReportIssue.setOnClickListener(
                v -> openReportIssue()
        );

        btnMyReports.setOnClickListener(
                v -> openMyReports()
        );



        navHome.setOnClickListener(v -> {

            loadUserProfile();


        });

        navReports.setOnClickListener(
                v -> openMyReports()
        );

        navProfile.setOnClickListener(
                v -> openProfile()
        );
    }

    // =========================
    // LOAD USER PROFILE
    // =========================

    private void loadUserProfile() {

        FirebaseUser currentUser =
                firebaseAuth.getCurrentUser();

        if (currentUser == null) {
            return;
        }

        firestore.collection("users")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(this, document -> {

                    if (document.exists()) {

                        String name =
                                document.getString("name");

                        if (name != null
                                && !name.trim().isEmpty()) {

                            tvWelcome.setText(
                                    "Hello, " + name
                            );

                        } else {

                            tvWelcome.setText(
                                    "Hello, User"
                            );
                        }

                    } else {

                        tvWelcome.setText("Hello, User");

                        showMessage("User profile not found");
                    }
                })
                .addOnFailureListener(this, e -> {

                    tvWelcome.setText("Hello, User");

                    showMessage(
                            "Unable to load user profile"
                    );
                });
    }

    // =========================
    // REAL-TIME REPORT OVERVIEW
    // =========================

    // =========================
    // NAVIGATION
    // =========================

    private void openReportIssue() {

        Intent intent = new Intent(
                MainActivity.this,
                ReportIssueActivity.class
        );

        startActivity(intent);
    }


    private void openMyReports() {

        Intent intent = new Intent(
                MainActivity.this,
                MyReportsActivity.class
        );

        startActivity(intent);
    }




    private void openProfile() {

        startActivity(new Intent(this, ProfileActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }

    private void openLoginPage() {

        Intent intent = new Intent(
                MainActivity.this,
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

            openLoginPage();

            return;
        }

        loadUserProfile();
        chatBadge.start();
    }

    @Override
    protected void onStop() {



        chatBadge.stop();
        super.onStop();
    }

    // =========================
    // DISPLAY MESSAGE
    // =========================

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}
