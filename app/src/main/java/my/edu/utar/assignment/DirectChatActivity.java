package my.edu.utar.assignment;

import android.os.Bundle;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.EdgeToEdge;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class DirectChatActivity extends AppCompatActivity {
    private final FirebaseAuth auth=FirebaseAuth.getInstance();
    private final FirebaseFirestore db=FirebaseFirestore.getInstance();
    private DocumentReference conversation;
    private ListenerRegistration listener;
    private TextView title,state;
    private EditText input;
    private Button send;
    private LinearLayout messages;
    private ScrollView scroll;
    private String uid,role,peer;
    
    private boolean ready,sending,started;
    private int generation,count;
    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved); EdgeToEdge.enable(this);setContentView(R.layout.activity_direct_chat);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.chatRoot),(v,i)->{
            androidx.core.graphics.Insets b=i.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.ime());
            v.setPadding(b.left,b.top,b.right,b.bottom);return i;
        });
        title=findViewById(R.id.chatTitle); state=findViewById(R.id.chatState);input=findViewById(R.id.chatInput);send=findViewById(R.id.chatSend);messages=findViewById(R.id.chatMessages);scroll=findViewById(R.id.chatScroll);
        findViewById(R.id.chatBack).setOnClickListener(v->finish());send.setOnClickListener(v->sendMessage());
        peer=getIntent().getStringExtra("userId");
    }
    @Override protected void onStart(){super.onStart();started=true;load();}
    @Override protected void onStop(){started=false;generation++;if(listener!=null){listener.remove();listener=null;}ready=false;super.onStop();}
    private boolean active(int token){FirebaseUser u=auth.getCurrentUser();return started&&!isFinishing()&&token==generation&&u!=null&&u.getUid().equals(uid);}
    private void load(){
        ready=false;count=0;messages.removeAllViews();controls();state.setText("Loading chat...");state.setVisibility(View.VISIBLE);
        FirebaseUser u=auth.getCurrentUser();if(u==null){finish();return;}uid=u.getUid();int token=++generation;
        if(!OfflineAccess.online(this)){
            String saved=OfflineAccess.role(this);
            if("admin".equals(saved)||"user".equals(saved)){role=saved;attachChat(token);return;}
            db.collection("admins").document(uid).get(Source.CACHE).addOnCompleteListener(a->{
                if(!active(token))return;
                if(a.isSuccessful()&&a.getResult().exists()){role="admin";attachChat(token);return;}
                db.collection("users").document(uid).get(Source.CACHE).addOnCompleteListener(uDoc->{
                    if(!active(token))return;
                    if(uDoc.isSuccessful()&&uDoc.getResult().exists()){role="user";attachChat(token);}else fail("No cached account. Connect to the internet.");
                });
            });return;
        }
        db.collection("admins").document(uid).get(Source.SERVER).addOnSuccessListener(d->{
            if(!active(token))return;role=d.exists()?"admin":"user";attachChat(token);
        }).addOnFailureListener(e->{if(active(token))fail("Unable to verify account. Reopen this page to retry.");});
    }
    private void attachChat(int token){
            String target="admin".equals(role)?peer:uid;
            if(target==null||target.isEmpty()||target.contains("/")){fail("Invalid conversation");return;}
            conversation=db.collection("chats").document(target);
            title.setText("admin".equals(role)?"User conversation":"Facility Support");
            if("admin".equals(role))db.collection("users").document(target).get().addOnSuccessListener(uDoc->{if(active(token)&&uDoc.exists())title.setText(uDoc.getString("name"));});
            listener=conversation.addSnapshotListener(MetadataChanges.INCLUDE,(snap,error)->{
                if(!active(token))return;
                if(error!=null||snap==null){fail("Unable to load chat. Reopen this page to retry.");return;}
                if(snap.getMetadata().isFromCache()&&!ready&&OfflineAccess.online(this))return;
                
                Object raw=snap.get("messages");List<?> list=raw instanceof List?(List<?>)raw:Collections.emptyList();
                count=list.size();render(list);ready=true;controls();
                if(OfflineAccess.online(this)&&!snap.getMetadata().isFromCache()&&snap.exists()&&!snap.getMetadata().hasPendingWrites()){
                    String field="admin".equals(role)?"adminRead":"userRead";
                    Long seen=snap.getLong(field);
                    if(seen!=null&&seen<count)conversation.update(field,count).addOnFailureListener(e->android.util.Log.w("Chat","Read marker failed",e));
                }
                state.setText(count==0?(snap.getMetadata().isFromCache()?"No cached messages. Connect to load chat.":"No messages yet. Start the conversation."):count>=100?"Chat limit reached (100 messages).":"");
                state.setVisibility(count==0||count>=100?View.VISIBLE:View.GONE);
            });
    }
    private void fail(String s){ready=false;messages.removeAllViews();state.setText(s);state.setVisibility(View.VISIBLE);controls();}
    private void controls(){boolean enabled=ready&&!sending&&count<100;input.setEnabled(enabled);send.setEnabled(enabled);}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    // Display-only message bubbles: no edit, delete or clear-history actions.
    private void render(List<?> list){
        messages.removeAllViews();
        for(Object item:list){if(!(item instanceof Map))continue;Map<?,?> msg=(Map<?,?>)item;boolean mine=uid.equals(msg.get("senderId"));
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.VERTICAL);row.setGravity(mine?Gravity.END:Gravity.START);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=dp(12);messages.addView(row,rp);
            TextView label=new TextView(this);label.setText(mine?"You":("admin".equals(msg.get("senderRole"))?"Admin":"User"));label.setTextColor(Color.parseColor("#64748B"));label.setTextSize(12);row.addView(label);
            TextView bubble=new TextView(this);bubble.setText(String.valueOf(msg.get("text")));bubble.setTextSize(15);bubble.setTextColor(mine?Color.WHITE:Color.parseColor("#172033"));bubble.setPadding(dp(12),dp(10),dp(12),dp(10));bubble.setMaxWidth((int)(getResources().getDisplayMetrics().widthPixels*.76));
            GradientDrawable bg=new GradientDrawable();bg.setColor(mine?Color.parseColor("#173C78"):Color.WHITE);bg.setCornerRadius(dp(14));bubble.setBackground(bg);row.addView(bubble,new LinearLayout.LayoutParams(-2,-2));
            Object time=msg.get("sentAt");if(time instanceof Timestamp){TextView date=new TextView(this);date.setText(new SimpleDateFormat("dd MMM, h:mm a",Locale.ENGLISH).format(((Timestamp)time).toDate()));date.setTextSize(11);date.setTextColor(Color.parseColor("#64748B"));row.addView(date);}
        }
        scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
    }
    private void sendMessage(){
        if(!OfflineAccess.require(this,"send message"))return;
        if(!ready||sending||count>=100)return;String text=input.getText().toString().trim();if(text.isEmpty()||text.length()>300)return;
        sending=true;controls();String sender=uid, senderRole=role;
        db.runTransaction(tx->{DocumentSnapshot snap=tx.get(conversation);
            Object raw=snap.get("messages");List<Object> next=new ArrayList<>();if(raw instanceof List)next.addAll((List<?>)raw);
            if(next.size()>=100)throw new FirebaseFirestoreException("Chat limit reached",FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED);
            Map<String,Object> msg=new HashMap<>();msg.put("senderId",sender);msg.put("senderRole",senderRole);msg.put("text",text);msg.put("sentAt",Timestamp.now());next.add(msg);if(snap.exists())tx.update(conversation,"messages",next);
            else {Map<String,Object> data=new HashMap<>();data.put("messages",next);data.put("adminRead",0);data.put("userRead",0);tx.set(conversation,data);}return null;
        }).addOnSuccessListener(v->{sending=false;if(!isDestroyed()){input.setText("");controls();}}).addOnFailureListener(e->{sending=false;if(!isDestroyed()){controls();Toast.makeText(this,"Message not sent: "+e.getMessage(),Toast.LENGTH_LONG).show();}});
    }
}
