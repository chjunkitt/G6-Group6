package my.edu.utar.assignment;
import android.content.Context;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.storage.FirebaseStorage;
import java.io.*;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

final class OfflinePhotoCache {
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();
    private static final long LIMIT=100L*1024*1024;
    private static File file(Context context,String uid,String path)throws Exception{
        File dir=new File(context.getCacheDir(),"evidence/"+uid);if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cache directory unavailable");
        byte[] digest=MessageDigest.getInstance("SHA-256").digest(path.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder key=new StringBuilder();for(byte b:digest)key.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return new File(dir,key.toString());
    }
    static Task<byte[]> load(Context context,String path,long max){
        Context c=context.getApplicationContext();FirebaseUser user=FirebaseAuth.getInstance().getCurrentUser();
        if(user==null)return Tasks.forException(new IOException("Not signed in"));String uid=user.getUid();
        if(!OfflineAccess.online(c))return Tasks.call(IO,()->read(c,uid,path,max));
        return FirebaseStorage.getInstance().getReference().child(path).getBytes(max).continueWithTask(IO,t->{
            if(!t.isSuccessful())throw t.getException()!=null?t.getException():new IOException("Photo unavailable");
            byte[] bytes=t.getResult();try{File f=file(c,uid,path);File tmp=File.createTempFile("photo-",".tmp",f.getParentFile());try{try(FileOutputStream out=new FileOutputStream(tmp)){out.write(bytes);}if(!tmp.renameTo(f))throw new IOException("Cache write failed");}finally{tmp.delete();}trim(f.getParentFile());}catch(Exception ignored){}return Tasks.forResult(bytes);
        });
    }
    private static byte[] read(Context c,String uid,String path,long max)throws Exception{
        File f=file(c,uid,path);long size=f.length();if(!f.isFile()||size<=0||size>max)throw new IOException("Photo not saved offline");byte[] bytes=new byte[(int)size];try(DataInputStream in=new DataInputStream(new FileInputStream(f))){in.readFully(bytes);}f.setLastModified(System.currentTimeMillis());return bytes;
    }
    private static void trim(File dir){File[] files=dir.listFiles(File::isFile);if(files==null)return;Arrays.sort(files,Comparator.comparingLong(File::lastModified));long total=0;for(File f:files)total+=f.length();for(File f:files){if(total<=LIMIT)break;long n=f.length();if(f.delete())total-=n;}}
}
