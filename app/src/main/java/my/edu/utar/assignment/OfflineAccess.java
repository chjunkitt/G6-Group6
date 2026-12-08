package my.edu.utar.assignment;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.widget.Toast;
import com.google.firebase.firestore.Source;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

final class OfflineAccess {
    private OfflineAccess() {}
    static boolean online(Context c) {
        ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
        if(cm==null)return false;
        NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
        return caps!=null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }
    static Source source(Context c){return online(c)?Source.SERVER:Source.CACHE;}
    static boolean require(Context c,String action){
        if(online(c))return true;
        Toast.makeText(c,"Cannot "+action+". No internet connection. Please reconnect and try again.",Toast.LENGTH_LONG).show();return false;
    }
    static void remember(Context c,String role){
        FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
        if(u!=null)c.getSharedPreferences("verified_session",Context.MODE_PRIVATE).edit().putString("uid",u.getUid()).putString("role",role).apply();
    }
    static String role(Context c){
        FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
        android.content.SharedPreferences s=c.getSharedPreferences("verified_session",Context.MODE_PRIVATE);
        return u!=null&&u.getUid().equals(s.getString("uid",""))?s.getString("role",""):"";
    }
    static void clear(Context c){c.getSharedPreferences("verified_session",Context.MODE_PRIVATE).edit().clear().apply();}
}
