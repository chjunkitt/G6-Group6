package my.edu.utar.assignment;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

public class AdminMainActivity extends AppCompatActivity {
    private ChatBadge chatBadge;

    private final FirebaseAuth auth=FirebaseAuth.getInstance();
    private TextView welcome,error;
    private View progress,retry,manage;
    private int version;
    private boolean ready;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if(!OfflineAccess.online(this)) android.widget.Toast.makeText(this,"You are offline. Showing saved data.",android.widget.Toast.LENGTH_LONG).show(); EdgeToEdge.enable(this); setContentView(R.layout.activity_admin_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main),(v,i)->{
            androidx.core.graphics.Insets b=i.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(b.left,b.top,b.right,b.bottom);return i;
        });
        welcome=findViewById(R.id.tvWelcome);error=findViewById(R.id.tvAdminHomeError);
        progress=findViewById(R.id.adminHomeProgress);retry=findViewById(R.id.btnAdminHomeRetry);
        manage=findViewById(R.id.btnManageReports);
        AdminNavigation.bind(this,0);
        chatBadge=new ChatBadge(this,true);
        manage.setOnClickListener(v->{if(ready){startActivity(new Intent(this,AdminActivity.class));finish();}});
        retry.setOnClickListener(v->load());
    }
    @Override protected void onStart(){super.onStart();load();chatBadge.start();}
    @Override protected void onStop(){version++;chatBadge.stop();super.onStop();}
    private void enabled(boolean value){ready=value;manage.setEnabled(value);findViewById(R.id.navReports).setEnabled(value);findViewById(R.id.navProfile).setEnabled(value);}
    private void load(){
        int token=++version;enabled(false);progress.setVisibility(View.VISIBLE);error.setVisibility(View.GONE);retry.setVisibility(View.GONE);
        FirebaseUser user=auth.getCurrentUser();if(user==null){exit();return;} String uid=user.getUid();
        FirebaseFirestore.getInstance().collection("admins").document(uid).get(OfflineAccess.source(this))
            .addOnSuccessListener(this,d->{if(!current(token,uid))return;if(!d.exists()){exit();return;}
                String name=d.getString("name");welcome.setText("Welcome, "+(name==null||name.trim().isEmpty()?"Admin":name)+"!");
                progress.setVisibility(View.GONE);enabled(true);
            }).addOnFailureListener(this,e->{if(!current(token,uid))return;progress.setVisibility(View.GONE);error.setText("Unable to verify admin account. Please retry.");error.setVisibility(View.VISIBLE);retry.setVisibility(View.VISIBLE);});
    }
    private boolean current(int token,String uid){return token==version&&!isFinishing()&&auth.getCurrentUser()!=null&&uid.equals(auth.getCurrentUser().getUid());}
    private void exit(){startActivity(new Intent(this,SplashActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));finish();}
}
