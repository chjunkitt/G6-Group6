package my.edu.utar.assignment;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class AdminProfileActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private TextView name, email, role, accountName, accountEmail, error;
    private View loading, retry, editName, changePassword;
    private String currentName = "";
    private boolean profileLoaded = false;
    private boolean busy = false;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_profile);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        name = findViewById(R.id.tvProfileName);
        email = findViewById(R.id.tvProfileEmail);
        role = findViewById(R.id.tvProfileRole);
        accountName = findViewById(R.id.tvAccountName);
        accountEmail = findViewById(R.id.tvAccountEmail);
        error = findViewById(R.id.tvProfileError);
        loading = findViewById(R.id.profileLoading);
        retry = findViewById(R.id.btnRetryProfile);
        editName = findViewById(R.id.rowEditName);
        changePassword = findViewById(R.id.rowChangePassword);
        editName.setOnClickListener(v -> editName());
        changePassword.setOnClickListener(v -> changePassword());
        retry.setOnClickListener(v -> loadProfile());
        findViewById(R.id.btnLogout).setOnClickListener(v -> confirmLogout());
        findViewById(R.id.navHome).setOnClickListener(v -> navigate(AdminMainActivity.class));
        findViewById(R.id.navReports).setOnClickListener(v -> navigate(AdminActivity.class));
        setTab(R.id.iconHome, R.id.textHome, false);
        setTab(R.id.iconReports, R.id.textReports, false);
        setTab(R.id.iconProfile, R.id.textProfile, true);
        try {
            String version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            ((TextView)findViewById(R.id.tvAppVersion)).setText("Version " + version);
        } catch (PackageManager.NameNotFoundException ignored) { }
    }

    @Override protected void onStart() {
        super.onStart();
        if (auth.getCurrentUser() == null) openLogin();
        else if (!busy) loadProfile();
    }

    private void setTab(int imageId, int textId, boolean selected) {
        int color = ContextCompat.getColor(this, selected ? R.color.primary_blue : R.color.text_secondary);
        ((ImageView)findViewById(imageId)).setColorFilter(color);
        TextView label = findViewById(textId);
        label.setTextColor(color);
        label.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void navigate(Class<?> destination) {
        if (busy) return;
        startActivity(new Intent(this, destination).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }

    private boolean active(String uid) {
        FirebaseUser user = auth.getCurrentUser();
        return !isFinishing() && !isDestroyed() && user != null && uid.equals(user.getUid());
    }

    private void loadProfile() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) { openLogin(); return; }
        String uid = user.getUid();
        profileLoaded = false;
        editName.setEnabled(false);
        changePassword.setEnabled(false);
        email.setText(user.getEmail());
        accountEmail.setText(user.getEmail());
        loading.setVisibility(View.VISIBLE);
        error.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
        db.collection("admins").document(uid).get(OfflineAccess.source(this)).addOnSuccessListener(doc -> {
            if (!active(uid)) return;
            loading.setVisibility(View.GONE);
            if (!doc.exists()) { openSplash(); return; }
            currentName = doc.getString("name");
            if (currentName == null) currentName = "";
            name.setText(currentName.isEmpty() ? "Administrator" : currentName);
            accountName.setText(currentName);
            role.setText("Administrator");
            profileLoaded = true;
            changePassword.setEnabled(!busy);
            editName.setEnabled(!busy);
        }).addOnFailureListener(e -> {
            if (active(uid)) profileError("Unable to load account information. Please retry.");
        });
    }

    private void profileError(String message) {
        loading.setVisibility(View.GONE);
        name.setText("Account information unavailable");
        error.setText(message);
        error.setVisibility(View.VISIBLE);
        retry.setVisibility(View.VISIBLE);
    }

    private LinearLayout dialogFields() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = (int)(24 * getResources().getDisplayMetrics().density);
        layout.setPadding(p, p / 2, p, 0);
        return layout;
    }

    private EditText field(LinearLayout parent, String hint, boolean password) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | (password ? InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_TEXT_FLAG_CAP_WORDS));
        parent.addView(input, new LinearLayout.LayoutParams(-1, -2));
        return input;
    }

    private void editName() {
        if(!OfflineAccess.require(this,"edit profile"))return;
        if (busy || !profileLoaded) return;
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) { openLogin(); return; }
        String uid = user.getUid();
        LinearLayout layout = dialogFields();
        EditText input = field(layout, "Full name", false);
        input.setText(currentName);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Edit Full Name").setView(layout)
                .setNegativeButton("Cancel", null).setPositiveButton("Save", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String updated = input.getText().toString().trim();
            if (updated.isEmpty() || updated.length() > 100) { input.setError("Enter 1–100 characters"); return; }
            if(!OfflineAccess.require(this,"save changes"))return;
            dialog.dismiss();
            setBusy(true);
            db.runTransaction(tx->{tx.update(db.collection("admins").document(uid),"name",updated);return null;}).addOnCompleteListener(task -> {
                if (!active(uid)) return;
                setBusy(false);
                if (task.isSuccessful()) {
                    currentName = updated; name.setText(updated); accountName.setText(updated);
                    message("Name updated successfully");
                } else message("Unable to update name. Please try again.");
            });
        }));
        dialog.show();
    }

    private void changePassword() {
        if(!OfflineAccess.require(this,"change password"))return;
        if (busy || !profileLoaded) return;
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) { openLogin(); return; }
        String address = user.getEmail();
        if (address == null) { message("Email/password account required"); return; }
        String uid = user.getUid();
        LinearLayout layout = dialogFields();
        EditText old = field(layout, "Current password", true);
        EditText next = field(layout, "New password", true);
        EditText confirm = field(layout, "Confirm new password", true);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Change Password").setView(layout)
                .setNegativeButton("Cancel", null).setPositiveButton("Update", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String previous = old.getText().toString();
            String password = next.getText().toString();
            if (previous.isEmpty()) { old.setError("Enter current password"); return; }
            if (password.length() < 6) { next.setError("At least 6 characters"); return; }
            if (password.equals(previous)) { next.setError("Choose a different password"); return; }
            if (!password.equals(confirm.getText().toString())) { confirm.setError("Passwords do not match"); return; }
            if(!OfflineAccess.require(this,"save changes"))return;
            dialog.dismiss();
            setBusy(true);
            user.reauthenticate(EmailAuthProvider.getCredential(address, previous)).addOnCompleteListener(reAuth -> {
                if (!active(uid)) return;
                if (!reAuth.isSuccessful()) { setBusy(false); message("Unable to verify current password. Check your password and connection."); return; }
                user.updatePassword(password).addOnCompleteListener(update -> {
                    if (!active(uid)) return;
                    setBusy(false);
                    message(update.isSuccessful() ? "Password updated successfully" : "Unable to update password. Check password requirements and try again.");
                });
            });
        }));
        dialog.show();
    }

    private void setBusy(boolean value) {
        busy = value;
        editName.setEnabled(!value && profileLoaded);
        changePassword.setEnabled(!value && profileLoaded);
        findViewById(R.id.btnLogout).setEnabled(!value);
        retry.setEnabled(!value);
        loading.setVisibility(value ? View.VISIBLE : View.GONE);
    }

    private void confirmLogout() {
        if (busy) return;
        new AlertDialog.Builder(this).setTitle("Logout").setMessage("Are you sure you want to log out?")
                .setNegativeButton("Cancel", null).setPositiveButton("Logout", (d, w) -> {
                    OfflineAccess.clear(this); auth.signOut(); openLogin();
                }).show();
    }

    private void openSplash() {
        startActivity(new Intent(this, SplashActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    private void openLogin() {
        startActivity(new Intent(this, RoleSelectionActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
    private void message(String text) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }
}
