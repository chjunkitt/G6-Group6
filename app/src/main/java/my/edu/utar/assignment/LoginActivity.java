package my.edu.utar.assignment;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {

    public static final String EXTRA_ROLE = "loginRole";
    private String expectedRole;
    // UI Components
    private EditText etEmail;
    private EditText etPassword;
    private Button btnLogin;
    private View btnRegister;
    private View btnForgotPassword;
    private ProgressBar loginProgressBar;

    // Firebase
    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        expectedRole = "admin".equals(getIntent().getStringExtra(EXTRA_ROLE)) ? "admin" : "user";
        firebaseAuth = FirebaseAuth.getInstance();
        if (firebaseAuth.getCurrentUser() != null) {
            startActivity(new Intent(this, SplashActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
            return;
        }

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_login);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main),
                (v, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    Insets keyboard = insets.getInsets(
                            WindowInsetsCompat.Type.ime()
                    );

                    v.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            Math.max(
                                    systemBars.bottom,
                                    keyboard.bottom
                            )
                    );

                    return insets;
                });

        // Initialize Firebase
        firestore = FirebaseFirestore.getInstance();

        initializeViews();
        ((android.widget.TextView)findViewById(R.id.tvLoginTitle)).setText("admin".equals(expectedRole) ? "Admin Login" : "User Login");
        findViewById(R.id.layoutRegisterSection).setVisibility("admin".equals(expectedRole) ? View.GONE : View.VISIBLE);
        findViewById(R.id.btnSwitchRole).setOnClickListener(v -> { if(btnLogin.isEnabled()) finish(); });

        setupClickListeners();
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { if (btnLogin.isEnabled()) finish(); }
        });

    }

    // Initialize UI Components
    private void initializeViews() {

        etEmail = findViewById(R.id.etEmail);

        etPassword = findViewById(R.id.etPassword);

        btnLogin = findViewById(R.id.btnLogin);

        btnRegister = findViewById(R.id.btnRegister);

        btnForgotPassword =
                findViewById(R.id.btnForgotPassword);

        loginProgressBar =
                findViewById(R.id.loginProgressBar);
    }

    // Button Click Listeners

    private void setupClickListeners() {

        btnLogin.setOnClickListener(v -> loginUser());

        btnForgotPassword.setOnClickListener(
                v -> resetPassword()
        );

        btnRegister.setOnClickListener(v -> {

            Intent intent = new Intent(
                    LoginActivity.this,
                    RegisterActivity.class
            );

            startActivity(intent);
        });
    }


    // Login User
    private void loginUser() {
        if(!OfflineAccess.require(this,"log in"))return;

        String email = etEmail.getText()
                .toString().trim();

        String password = etPassword.getText()
                .toString();

        // Validate Email
        if (email.isEmpty()) {

            etEmail.setError("Please enter your email");

            etEmail.requestFocus();

            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            etEmail.setError("Invalid email address");

            etEmail.requestFocus();

            return;
        }

        // Validate Password
        if (password.isEmpty()) {

            etPassword.setError("Please enter your password");

            etPassword.requestFocus();

            return;
        }

        setLoading(true);

        // Firebase Authentication
        firebaseAuth.signInWithEmailAndPassword(
                email,
                password
        ).addOnCompleteListener(this, task -> {

            if (task.isSuccessful()) {

                FirebaseUser user =
                        firebaseAuth.getCurrentUser();

                if (user != null) {

                    checkUserRole(user.getUid());

                } else {

                    firebaseAuth.signOut();

                    setLoading(false);

                    showMessage("Unable to retrieve user");
                }

            } else {

                setLoading(false);

                showMessage(
                        "Login failed. Please check your credentials."
                );
            }
        });
    }

    // Check User Role in Firestore
    private void checkUserRole(String userId) {

        firestore.collection("admin".equals(expectedRole) ? "admins" : "users")
                .document(userId)
                .get(com.google.firebase.firestore.Source.SERVER)
                .addOnSuccessListener(this, documentSnapshot -> {

                    if (!documentSnapshot.exists()) {

                        firebaseAuth.signOut();

                        setLoading(false);

                        showMessage("Account not found for this login type.");

                        return;
                    }

                    if ("admin".equals(expectedRole)) {
                        openUserHome();
                    } else {
                        firestore.collection("admins").document(userId)
                            .get(com.google.firebase.firestore.Source.SERVER)
                            .addOnSuccessListener(this, admin -> {
                                if (admin.exists()) {
                                    firebaseAuth.signOut(); setLoading(false);
                                    showMessage("Please use Admin Login.");
                                } else { openUserHome(); }
                            }).addOnFailureListener(this, e -> {
                                firebaseAuth.signOut(); setLoading(false);
                                showMessage("Unable to verify account. Please retry.");
                            });
                    }
                })
                .addOnFailureListener(this, e -> {

                    firebaseAuth.signOut();

                    setLoading(false);

                    showMessage(
                            "Unable to retrieve user information"
                    );
                });
    }

    // Open User Home Page
    private void openUserHome() {
        OfflineAccess.remember(this,expectedRole);

        Intent intent = new Intent(
                LoginActivity.this,
                "admin".equals(expectedRole) ? AdminMainActivity.class : MainActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    // Forgot Password
    private void resetPassword() {
        if(!OfflineAccess.require(this,"reset password"))return;

        String email = etEmail.getText()
                .toString().trim();

        if (email.isEmpty()) {

            etEmail.setError("Please enter your email");

            etEmail.requestFocus();

            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            etEmail.setError("Invalid email address");

            return;
        }

        setLoading(true);

        firebaseAuth.sendPasswordResetEmail(email)
                .addOnCompleteListener(this, task -> {

                    setLoading(false);

                    if (task.isSuccessful()) {

                        showMessage(
                                "If the account exists, a password reset email will be sent."
                        );

                    } else {

                        showMessage(
                                "Unable to send password reset email"
                        );
                    }
                });
    }

    // Loading Indicator
    private void setLoading(boolean loading) {

        loginProgressBar.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnLogin.setEnabled(!loading);
        findViewById(R.id.btnSwitchRole).setEnabled(!loading);

        btnRegister.setEnabled(!loading);

        btnForgotPassword.setEnabled(!loading);

        etEmail.setEnabled(!loading);

        etPassword.setEnabled(!loading);

        btnLogin.setText(
                loading ? "Please wait..." : "Login"
        );
    }

    // Display Toast Message
    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }
}
