package my.edu.utar.assignment;
import android.app.Activity;
import android.content.Intent;
import android.view.View;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.util.*;

final class ChatBadge {
    private final Activity activity; private final boolean admin; private final View dot;
    private ListenerRegistration listener;
    ChatBadge(Activity a,boolean admin){this.activity=a;this.admin=admin;dot=a.findViewById(R.id.chatUnreadDot);a.findViewById(R.id.btnChat).setOnClickListener(v->a.startActivity(new Intent(a,admin?AdminMessagesActivity.class:DirectChatActivity.class)));}
    static List<?> messages(DocumentSnapshot d){Object o=d.get("messages");return o instanceof List?(List<?>)o:Collections.emptyList();}
    static boolean unread(DocumentSnapshot d,boolean admin){List<?> l=messages(d);Long seen=d.getLong(admin?"adminRead":"userRead");long start=seen==null?0:Math.max(0,seen);for(long i=start;i<l.size();i++){Object o=l.get((int)i);if(o instanceof Map && (admin?"user":"admin").equals(((Map<?,?>)o).get("senderRole")))return true;}return false;}
    void start(){stop();if(FirebaseAuth.getInstance().getCurrentUser()==null)return;String uid=FirebaseAuth.getInstance().getCurrentUser().getUid();CollectionReference chats=FirebaseFirestore.getInstance().collection("chats");if(admin)listener=chats.addSnapshotListener((s,e)->{if(e!=null||s==null)return;boolean any=false;for(DocumentSnapshot d:s)if(unread(d,true)){any=true;break;}dot.setVisibility(any?View.VISIBLE:View.GONE);});else listener=chats.document(uid).addSnapshotListener((d,e)->{if(e==null&&d!=null)dot.setVisibility(d.exists()&&unread(d,false)?View.VISIBLE:View.GONE);});}
    void stop(){if(listener!=null){listener.remove();listener=null;}}
}
