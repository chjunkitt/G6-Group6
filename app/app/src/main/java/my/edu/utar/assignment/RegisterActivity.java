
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
import com.google.firebase.firestore.FieldValue;

import java.util.HashMap;
import java.util.Map;

public class RegisterActivity extends AppCompatActivity {

    // UI Components
    private EditText etFullName;
    private EditText etRegisterEmail;
    private EditText etRegisterPassword;
    private EditText etConfirmPassword;

    private Button btnCreateAccount;
    private View btnBackToLogin;
    private View btnGoToLogin;

    private ProgressBar registerProgressBar;

    // Firebase
    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_register);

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

        firebaseAuth = FirebaseAuth.getInstance();

        firestore = FirebaseFirestore.getInstance();

        initializeViews();

        setupClickListeners();
    }

    // Initialize XML Components
    private void initializeViews() {

        etFullName = findViewById(R.id.etFullName);

        etRegisterEmail =
                findViewById(R.id.etRegisterEmail);

        etRegisterPassword =
                findViewById(R.id.etRegisterPassword);

        etConfirmPassword =
                findViewById(R.id.etConfirmPassword);

        btnCreateAccount =
                findViewById(R.id.btnCreateAccount);

        btnBackToLogin =
                findViewById(R.id.btnBackToLogin);

        btnGoToLogin =
                findViewById(R.id.btnGoToLogin);

        registerProgressBar =
                findViewById(R.id.registerProgressBar);
    }

    // Setup Buttons
    private void setupClickListeners() {

        btnBackToLogin.setOnClickListener(
                v -> finish()
        );

        btnGoToLogin.setOnClickListener(
                v -> finish()
        );

        btnCreateAccount.setOnClickListener(
                v -> registerUser()
        );
    }

    // Register User
    private void registerUser() {
        if(!OfflineAccess.require(this,"register"))return;

        String fullName = etFullName.getText()
                .toString().trim();

        String email = etRegisterEmail.getText()
                .toString().trim();

        String password = etRegisterPassword.getText()
                .toString();

        String confirmPassword =
                etConfirmPassword.getText().toString();

        // Validate Full Name
        if (fullName.isEmpty()) {

            etFullName.setError(
                    "Please enter your full name"
            );

            etFullName.requestFocus();

            return;
        }

        // Validate Email
        if (email.isEmpty()) {

            etRegisterEmail.setError(
                    "Please enter your email"
            );

            etRegisterEmail.requestFocus();

            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            etRegisterEmail.setError(
                    "Invalid email address"
            );

            etRegisterEmail.requestFocus();

            return;
        }

        // Validate Password
        if (password.isEmpty()) {

            etRegisterPassword.setError(
                    "Please enter your password"
            );

            etRegisterPassword.requestFocus();

            return;
        }

        if (password.length() < 6) {

            etRegisterPassword.setError(
                    "Password must contain at least 6 characters"
            );

            etRegisterPassword.requestFocus();

            return;
        }

        // Validate Confirm Password
        if (confirmPassword.isEmpty()) {

            etConfirmPassword.setError(
                    "Please confirm your password"
            );

            etConfirmPassword.requestFocus();

            return;
        }

        if (!password.equals(confirmPassword)) {

            etConfirmPassword.setError(
                    "Passwords do not match"
            );

            etConfirmPassword.requestFocus();

            return;
        }

        setLoading(true);

        // Create Firebase Authentication Account
        firebaseAuth.createUserWithEmailAndPassword(
                email,
                password
        ).addOnCompleteListener(this, task -> {

            if (task.isSuccessful()) {

                FirebaseUser user =
                        firebaseAuth.getCurrentUser();

                if (user != null) {

                    saveUserProfile(
                            user,
                            fullName,
                            email
                    );

                } else {

                    setLoading(false);

                    showMessage(
                            "Unable to retrieve user account"
                    );
                }

            } else {

                setLoading(false);

                String errorMessage =
                        "Registration failed";

                if (task.getException() != null) {

                    errorMessage =
                            task.getException().getMessage();
                }

                showMessage(errorMessage);
            }
        });
    }

    // Save User Information to Firestore
    private void saveUserProfile(
            FirebaseUser user,
            String fullName,
            String email
    ) {

        String userId = user.getUid();

        Map<String, Object> userData = new HashMap<>();

        userData.put("name", fullName);

        userData.put("email", email);



        userData.put(
                "createdAt",
                FieldValue.serverTimestamp()
        );

        firestore.collection("users")
                .document(userId)
                .set(userData)
                .addOnSuccessListener(this, unused -> {

                    setLoading(false);

                    showMessage(
                            "Account created successfully"
                    );

                    openUserHome();
                })
                .addOnFailureListener(this, e -> {

                    // Remove incomplete Authentication account
                    user.delete()
                            .addOnCompleteListener(
                                    this,
                                    deleteTask -> {

                                        firebaseAuth.signOut();

                                        setLoading(false);

                                        if (deleteTask.isSuccessful()) {

                                            showMessage(
                                                    "Unable to save profile. Please register again."
                                            );

                                        } else {

                                            showMessage(
                                                    "Profile setup failed. Please contact support."
                                            );
                                        }
                                    });
                });
    }

    // Open User Home Page
    private void openUserHome() {
        OfflineAccess.remember(this,"user");

        Intent intent = new Intent(
                RegisterActivity.this,
                MainActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    // Loading Indicator
    private void setLoading(boolean loading) {

        registerProgressBar.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnCreateAccount.setEnabled(!loading);

        btnBackToLogin.setEnabled(!loading);

        btnGoToLogin.setEnabled(!loading);

        etFullName.setEnabled(!loading);

        etRegisterEmail.setEnabled(!loading);

        etRegisterPassword.setEnabled(!loading);

        etConfirmPassword.setEnabled(!loading);

        btnCreateAccount.setText(
                loading
                        ? "Creating Account..."
                        : "Create Account"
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
