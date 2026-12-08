package my.edu.utar.assignment;
import android.content.Intent;
import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;
public class RoleSelectionActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseAuth.getInstance().getCurrentUser()!=null) {
            startActivity(new Intent(this,SplashActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK)); finish(); return;
        }
        EdgeToEdge.enable(this); setContentView(R.layout.activity_role_selection);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main),(v,i)->{androidx.core.graphics.Insets b=i.getInsets(WindowInsetsCompat.Type.systemBars());v.setPadding(b.left,b.top,b.right,b.bottom);return i;});
        findViewById(R.id.btnUserLogin).setOnClickListener(v->open("user"));
        findViewById(R.id.btnAdminLogin).setOnClickListener(v->open("admin"));
    }
    private void open(String role){startActivity(new Intent(this,LoginActivity.class).putExtra(LoginActivity.EXTRA_ROLE,role));}
}
