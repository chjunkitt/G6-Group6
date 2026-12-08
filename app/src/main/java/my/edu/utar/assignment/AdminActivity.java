package my.edu.utar.assignment;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.*;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.*;
import com.google.firebase.firestore.*;
import java.util.*;
public class AdminActivity extends AppCompatActivity {
    private final FirebaseAuth auth=FirebaseAuth.getInstance();
    private final FirebaseFirestore db=FirebaseFirestore.getInstance();
    private final List<FacilityReport> reports=new ArrayList<>();
    private FacilityReportAdapter adapter;
    private ListenerRegistration listener;
    private TextView message,count,name;
    private View progress;
    private Spinner blocks;
    private ChipGroup chips;
    private boolean ready=false, started=false;
    private int version=0;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state); EdgeToEdge.enable(this); setContentView(R.layout.activity_admin);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main),(v,i)->{androidx.core.graphics.Insets b=i.getInsets(WindowInsetsCompat.Type.systemBars());v.setPadding(b.left,b.top,b.right,b.bottom);return i;});
        message=findViewById(R.id.tvAdminMessage); count=findViewById(R.id.tvReportCount); name=findViewById(R.id.tvAdminName); progress=findViewById(R.id.adminProgress);
        RecyclerView rv=findViewById(R.id.rvAdminReports); rv.setLayoutManager(new LinearLayoutManager(this));
        adapter=new FacilityReportAdapter(this,r->{if(ready)startActivity(new Intent(this,ReportDetailsActivity.class).putExtra(ReportDetailsActivity.EXTRA_REPORT_ID,r.getReportId()).putExtra(ReportDetailsActivity.EXTRA_ADMIN_MODE,true));}); rv.setAdapter(adapter);
        chips=findViewById(R.id.reportFilterGroup); chips.setOnCheckedStateChangeListener((g,ids)->applyFilter());
        blocks=findViewById(R.id.spAdminBlock); String[] options=new String[27]; options[0]="All Blocks"; for(int i=1;i<27;i++)options[i]="Block "+(char)('A'+i-1);
        ArrayAdapter<String> blockAdapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,options);blockAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);blocks.setAdapter(blockAdapter);
        blocks.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){applyFilter();} public void onNothingSelected(AdapterView<?> p){}});
        findViewById(R.id.btnAdminRefresh).setOnClickListener(v->load());
        AdminNavigation.bind(this, 1);
    }
    @Override protected void onStart(){super.onStart();started=true;load();}
    @Override protected void onStop(){started=false;version++;stopListener();super.onStop();}
    private void stopListener(){if(listener!=null){listener.remove();listener=null;}}
    private void exit(){startActivity(new Intent(this,SplashActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));finish();}
    private boolean current(int token,String uid){return started&&!isFinishing()&&token==version&&auth.getCurrentUser()!=null&&uid.equals(auth.getCurrentUser().getUid());}
    private void load(){
        stopListener(); int token=++version; ready=false;reports.clear();adapter.setReports(reports);count.setText("0 reports");progress.setVisibility(View.VISIBLE);message.setVisibility(View.VISIBLE);message.setText("Loading reports...");
        FirebaseUser user=auth.getCurrentUser();if(user==null){exit();return;}String uid=user.getUid();
        db.collection("admins").document(uid).get(OfflineAccess.source(this)).addOnSuccessListener(this,d->{
            if(!current(token,uid))return;
            if(!d.exists()){Toast.makeText(this,"Admin access required",Toast.LENGTH_LONG).show();auth.signOut();exit();return;}
            String n=d.getString("name");name.setText(n==null?"Admin":"Hello, "+n);
            listener=db.collection("reports").addSnapshotListener(MetadataChanges.INCLUDE,(snap,error)->{
                if(!current(token,uid))return;
                if(error!=null||snap==null){fail("Unable to load reports. Tap Refresh.");return;}
                // Do not show previously cached reports until server authorization succeeds.
                if(snap.getMetadata().isFromCache()&&!ready&&OfflineAccess.online(this))return;
                reports.clear();for(DocumentSnapshot doc:snap.getDocuments())reports.add(FacilityReport.fromDocument(doc));
                reports.sort((a,b)->Long.compare(b.getCreatedAtMillis(),a.getCreatedAtMillis()));ready=true;progress.setVisibility(View.GONE);applyFilter();
            });
        }).addOnFailureListener(this,e->{if(current(token,uid))fail("Unable to verify admin account. Tap Refresh.");});
    }
    private void fail(String text){ready=false;reports.clear();adapter.setReports(reports);count.setText("0 reports");progress.setVisibility(View.GONE);message.setText(text);message.setVisibility(View.VISIBLE);}
    private void applyFilter(){if(!ready)return;List<FacilityReport> filtered=new ArrayList<>();int id=chips.getCheckedChipId();String status=id==R.id.chipPending?"pending":id==R.id.chipInProgress?"in_progress":id==R.id.chipResolved?"resolved":id==R.id.chipCancelled?"cancelled":"all";String block=blocks.getSelectedItem()==null?"All Blocks":blocks.getSelectedItem().toString();for(FacilityReport r:reports)if(("all".equals(status)||status.equals(r.getStatus()))&&("All Blocks".equals(block)||block.equals(r.getLocation())))filtered.add(r);adapter.setReports(filtered);count.setText(filtered.size()+" reports");message.setText(OfflineAccess.online(this)?"No reports found.":"No matching cached reports.");message.setVisibility(filtered.isEmpty()?View.VISIBLE:View.GONE);}
}
