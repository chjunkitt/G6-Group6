package my.edu.utar.assignment;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextWatcher;
import android.text.Editable;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.EdgeToEdge;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.util.*;

public class AdminMessagesActivity extends AppCompatActivity {
    private final FirebaseFirestore db=FirebaseFirestore.getInstance();
    private final Map<String,DocumentSnapshot> users=new HashMap<>(), chats=new HashMap<>();
    private ListenerRegistration userListener,chatListener;
    private LinearLayout rows; private EditText search; private TextView state;private boolean usersReady,chatsReady,failed;private int generation;
    @Override protected void onCreate(Bundle b){super.onCreate(b);EdgeToEdge.enable(this);setContentView(R.layout.activity_admin_messages);ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.messageRoot),(v,i)->{androidx.core.graphics.Insets x=i.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.ime());v.setPadding(x.left,x.top,x.right,x.bottom);return i;});rows=findViewById(R.id.messageRows);state=findViewById(R.id.messageState);search=findViewById(R.id.messageSearch);findViewById(R.id.messageBack).setOnClickListener(v->finish());search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){render();}public void afterTextChanged(Editable e){}});}
    @Override protected void onStart(){super.onStart();int token=++generation;users.clear();chats.clear();usersReady=false;chatsReady=false;failed=false;render();if(FirebaseAuth.getInstance().getCurrentUser()==null){finish();return;}String uid=FirebaseAuth.getInstance().getCurrentUser().getUid();db.collection("admins").document(uid).get(OfflineAccess.source(this)).addOnSuccessListener(d->{if(token!=generation)return;if(!d.exists()){finish();return;}userListener=db.collection("users").addSnapshotListener((s,e)->{if(token!=generation)return;if(e!=null||s==null){failed=true;render();return;}users.clear();for(DocumentSnapshot x:s)users.put(x.getId(),x);usersReady=true;render();});chatListener=db.collection("chats").addSnapshotListener((s,e)->{if(token!=generation)return;if(e!=null||s==null){failed=true;render();return;}chats.clear();for(DocumentSnapshot x:s)chats.put(x.getId(),x);chatsReady=true;render();});}).addOnFailureListener(e->{if(token==generation){failed=true;render();}});}
    @Override protected void onStop(){generation++;if(userListener!=null)userListener.remove();if(chatListener!=null)chatListener.remove();super.onStop();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private String name(DocumentSnapshot d){String n=d.getString("name");return n==null?"User":n;}
    private long last(String id){DocumentSnapshot d=chats.get(id);if(d==null)return 0;List<?> l=ChatBadge.messages(d);if(l.isEmpty()||!(l.get(l.size()-1) instanceof Map))return 0;Object t=((Map<?,?>)l.get(l.size()-1)).get("sentAt");return t instanceof com.google.firebase.Timestamp?((com.google.firebase.Timestamp)t).toDate().getTime():0;}
    private void render(){rows.removeAllViews();if(failed||!usersReady||!chatsReady){state.setVisibility(View.VISIBLE);state.setText(failed?"Unable to load messages. Reopen to retry.":"Loading messages...");return;}String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);List<String> ids=new ArrayList<>(users.keySet());ids.sort((a,b)->{int c=Long.compare(last(b),last(a));return c!=0?c:name(users.get(a)).compareToIgnoreCase(name(users.get(b)));});int n=0;for(String id:ids){DocumentSnapshot u=users.get(id),d=chats.get(id);String email=u.getString("email");if(!(name(u)+" "+email).toLowerCase(Locale.ROOT).contains(q))continue;n++;LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.VERTICAL);row.setPadding(dp(16),dp(12),dp(16),dp(12));row.setBackgroundResource(R.drawable.bg_card);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(10);rows.addView(row,p);TextView title=new TextView(this);boolean unread=d!=null&&ChatBadge.unread(d,true);title.setText((unread?"🔴  ":"")+name(u));title.setTextColor(0xff172033);title.setTextSize(17);title.setTypeface(null,android.graphics.Typeface.BOLD);row.addView(title);TextView sub=new TextView(this);List<?> l=d==null?Collections.emptyList():ChatBadge.messages(d);String preview=l.isEmpty()?"Start conversation":String.valueOf(((Map<?,?>)l.get(l.size()-1)).get("text"));sub.setText((email==null?"":email+"\n")+preview);sub.setTextColor(0xff64748b);sub.setMaxLines(3);row.addView(sub);row.setOnClickListener(v->startActivity(new Intent(this,DirectChatActivity.class).putExtra("userId",id)));}state.setVisibility(n==0?View.VISIBLE:View.GONE);state.setText("No users found.");}
}
