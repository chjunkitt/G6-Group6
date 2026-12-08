package my.edu.utar.assignment;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageMetadata;
import com.google.firebase.storage.StorageException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FirebaseStorageHelper {
    public static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private final Context context;
    private final FirebaseStorage storage = FirebaseStorage.getInstance();
    public FirebaseStorageHelper(Context context) { this.context = context.getApplicationContext(); storage.setMaxUploadRetryTimeMillis(15000); storage.setMaxOperationRetryTimeMillis(15000); }
    public interface UploadCallback { void onSuccess(String path); void onFailure(String error); void onProgress(int percent); }
    public interface CleanupCallback { void onComplete(boolean success); }

    public static Bitmap decodePhoto(Context context, Uri uri, int maxSide) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(in, null, o); }
        if (o.outWidth <= 0 || o.outHeight <= 0) throw new IOException("Unsupported photo format");
        o.inSampleSize = 1;
        while (o.outWidth / o.inSampleSize > maxSide || o.outHeight / o.inSampleSize > maxSide) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        Bitmap bitmap;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) { bitmap = BitmapFactory.decodeStream(in, null, o); }
        if (bitmap == null) throw new IOException("Unable to read photo");
        return bitmap;
    }
    public void uploadPhoto(String path, Uri uri, Bitmap captured, UploadCallback callback) {
        if(!OfflineAccess.online(context)){callback.onFailure("No internet connection");return;}
        WORKER.execute(() -> {
            try {
                Bitmap bitmap = captured != null ? captured : decodePhoto(context, uri, 2048);
                byte[] bytes;
                try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    int quality = 90;
                    do {
                        out.reset();
                        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) throw new IOException("Unable to encode photo");
                        quality -= 10;
                    } while (out.size() > MAX_IMAGE_SIZE && quality >= 30);
                    if (out.size() > MAX_IMAGE_SIZE) throw new IOException("Photo exceeds 5 MB");
                    bytes = out.toByteArray();
                } finally { if (captured == null) bitmap.recycle(); }
                new Handler(Looper.getMainLooper()).post(() -> storage.getReference().child(path)
                    .putBytes(bytes, new StorageMetadata.Builder().setContentType("image/jpeg").build())
                    .addOnProgressListener(s -> { if (s.getTotalByteCount() > 0) callback.onProgress((int)(100L*s.getBytesTransferred()/s.getTotalByteCount())); })
                    .addOnSuccessListener(s -> callback.onSuccess(path))
                    .addOnFailureListener(e -> callback.onFailure(e.getMessage())));
            } catch (Exception e) { new Handler(Looper.getMainLooper()).post(() -> callback.onFailure(e.getMessage())); }
        });
    }
    public void deletePhotos(List<String> paths, CleanupCallback callback) { deleteNext(paths, 0, true, callback); }
    private void deleteNext(List<String> paths, int index, boolean ok, CleanupCallback callback) {
        if (index >= paths.size()) { callback.onComplete(ok); return; }
        storage.getReference().child(paths.get(index)).delete()
            .addOnSuccessListener(v -> deleteNext(paths, index+1, ok, callback))
            .addOnFailureListener(e -> {
                boolean missing = e instanceof StorageException && ((StorageException)e).getErrorCode() == StorageException.ERROR_OBJECT_NOT_FOUND;
                if (!missing) android.util.Log.e("ReportSubmit", "Evidence cleanup failed", e);
                deleteNext(paths, index+1, ok && missing, callback);
            });
    }
}
