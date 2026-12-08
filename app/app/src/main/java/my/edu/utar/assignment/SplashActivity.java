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

public class SplashActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private FirebaseAuth.AuthStateListener authListener;
    private View progress, retry, signOut;
    private TextView status;
    private int requestVersion;
    private boolean navigated;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_splash);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.splashRoot), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        androidx.core.view.WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
        androidx.core.view.WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightNavigationBars(false);
        progress = findViewById(R.id.splashProgress);
        retry = findViewById(R.id.btnSplashRetry);
        signOut = findViewById(R.id.btnSplashSignOut);
        status = findViewById(R.id.tvSplashStatus);
        auth = FirebaseAuth.getInstance();
        authListener = firebaseAuth -> checkSession();
        retry.setOnClickListener(v -> checkSession());
        signOut.setOnClickListener(v -> {
            OfflineAccess.clear(this); auth.signOut();
            navigate(RoleSelectionActivity.class);
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        auth.addAuthStateListener(authListener);
    }

    @Override
    protected void onStop() {
        auth.removeAuthStateListener(authListener);
        requestVersion++;
        super.onStop();
    }

    private void checkSession() {
        if (navigated || isFinishing() || isDestroyed()) return;
        final int version = ++requestVersion;
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            navigate(RoleSelectionActivity.class);
            return;
        }
        final String uid = user.getUid();
        progress.setVisibility(View.VISIBLE);
        retry.setVisibility(View.GONE);
        signOut.setVisibility(View.GONE);
        status.setText("Checking your account...");
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        if (!OfflineAccess.online(this)) {
            String role=OfflineAccess.role(this);
            if ("admin".equals(role)) { navigate(AdminMainActivity.class); return; }
            if ("user".equals(role)) { navigate(MainActivity.class); return; }
            // Existing installations: require a cached positive account document.
            db.collection("admins").document(uid).get(com.google.firebase.firestore.Source.CACHE)
                .addOnCompleteListener(this, a -> {
                    if(!isCurrent(version,uid))return;
                    if(a.isSuccessful() && a.getResult().exists()){navigate(AdminMainActivity.class);return;}
                    db.collection("users").document(uid).get(com.google.firebase.firestore.Source.CACHE)
                        .addOnCompleteListener(this, u -> {
                            if(!isCurrent(version,uid))return;
                            if(u.isSuccessful() && u.getResult().exists())navigate(MainActivity.class);
                            else showRetry();
                        });
                });
            return;
        }
        db.collection("admins").document(uid).get(com.google.firebase.firestore.Source.SERVER)
            .addOnSuccessListener(this, admin -> {
                if (!isCurrent(version, uid)) return;
                if (admin.exists()) { OfflineAccess.remember(this,"admin"); navigate(AdminMainActivity.class); return; }
                db.collection("users").document(uid).get(com.google.firebase.firestore.Source.SERVER)
                    .addOnSuccessListener(this, profile -> {
                        if (!isCurrent(version, uid)) return;
                        if (profile.exists()) { OfflineAccess.remember(this,"user"); navigate(MainActivity.class); }
                        else rejectAccount("Account profile not found");
                    }).addOnFailureListener(this, e -> { if (isCurrent(version, uid)) showRetry(); });
            }).addOnFailureListener(this, e -> { if (isCurrent(version, uid)) showRetry(); });
    }

    private boolean isCurrent(int version, String uid) {
        FirebaseUser current = auth.getCurrentUser();
        return !navigated && !isFinishing() && !isDestroyed()
                && version == requestVersion && current != null && uid.equals(current.getUid());
    }

    private void showRetry() {
        progress.setVisibility(View.GONE);
        status.setText("Unable to load your account. Please check your connection.");
        retry.setVisibility(View.VISIBLE);
        signOut.setVisibility(View.VISIBLE);
    }

    private void rejectAccount(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        OfflineAccess.clear(this); auth.signOut();
        navigate(RoleSelectionActivity.class);
    }

    private void navigate(Class<?> destination) {
        if (navigated || isFinishing() || isDestroyed()) return;
        navigated = true;
        Intent intent = new Intent(this, destination);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
