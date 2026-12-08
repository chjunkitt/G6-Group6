package my.edu.utar.assignment;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.*;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.*;
import java.util.*;

public class ReportIssueActivity extends AppCompatActivity {
    private static final String TAG = "ReportSubmit";
    private static final int MAX_PHOTOS = 5;
    private EditText etReportTitle, etDescription;
    private MaterialAutoCompleteTextView etLocation;
    private View btnAddAttachment, btnBack, layoutUploadProgress;
    private Button btnSubmitReport;
    private TextView tvPhotoCount, tvUploadProgress;
    private ProgressBar uploadProgressBar;
    private LinearLayout layoutPhotoGrid;
    private FirebaseStorageHelper storageHelper;
    private boolean isSubmitting;
    private final List<Photo> photos = new ArrayList<>();
    private static class Photo {
        final Uri uri; final Bitmap captured; final Bitmap preview;
        Photo(Uri uri, Bitmap captured, Bitmap preview) { this.uri=uri; this.captured=captured; this.preview=preview; }
    }
    private final ActivityResultLauncher<Void> cameraLauncher = registerForActivityResult(
        new ActivityResultContracts.TakePicturePreview(), bitmap -> {
            if (bitmap != null && photos.size() < MAX_PHOTOS) { photos.add(new Photo(null, bitmap, bitmap)); renderPhotos(); }
        });
    private final ActivityResultLauncher<PickVisualMediaRequest> galleryLauncher = registerForActivityResult(
        new ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS), uris -> {
            int skipped=0;
            for (Uri uri : uris) {
                if (photos.size() >= MAX_PHOTOS) { skipped++; continue; }
                boolean duplicate=false;
                for (Photo p : photos) if (uri.equals(p.uri)) duplicate=true;
                if (duplicate) continue;
                try {
                    String type=getContentResolver().getType(uri);
                    if (type == null || !type.startsWith("image/")) { skipped++; continue; }
                    Bitmap preview=FirebaseStorageHelper.decodePhoto(this, uri, 512);
                    photos.add(new Photo(uri, null, preview));
                } catch (Exception e) { Log.e(TAG,"Cannot open selected photo",e); skipped++; }
            }
            renderPhotos();
            if (skipped>0) showMessage("Some photos were skipped. Maximum 5 supported photos.");
        });
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_report_issue);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main),(v,insets)->{
            Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime=insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom)); return insets;
        });
        if (FirebaseAuth.getInstance().getCurrentUser()==null) { openLoginPage(); return; }
        storageHelper=new FirebaseStorageHelper(this);
        etReportTitle=findViewById(R.id.etReportTitle); etLocation=findViewById(R.id.etLocation); etDescription=findViewById(R.id.etDescription);
        btnBack=findViewById(R.id.btnBack); btnSubmitReport=findViewById(R.id.btnSubmitReport); btnAddAttachment=findViewById(R.id.btnAddAttachment);
        tvPhotoCount=findViewById(R.id.tvPhotoCount); layoutPhotoGrid=findViewById(R.id.layoutPhotoGrid);
        layoutUploadProgress=findViewById(R.id.layoutUploadProgress); tvUploadProgress=findViewById(R.id.tvUploadProgress); uploadProgressBar=findViewById(R.id.uploadProgressBar);
        String[] blocks=new String[26]; for(int i=0;i<26;i++) blocks[i]="Block "+(char)('A'+i);
        etLocation.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_dropdown_item_1line,blocks));
        etLocation.setOnClickListener(v->etLocation.showDropDown()); etLocation.setOnItemClickListener((a,b,c,d)->etLocation.setError(null));
        btnBack.setOnClickListener(v->{if(!isSubmitting)finish();});
        btnSubmitReport.setOnClickListener(v->submitReport()); btnAddAttachment.setOnClickListener(v->showMediaOptions());
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true){public void handleOnBackPressed(){if(isSubmitting)showMessage("Submission in progress");else finish();}});
        renderPhotos();
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void renderPhotos(){
        if(layoutPhotoGrid==null)return;
        layoutPhotoGrid.removeAllViews();
        tvPhotoCount.setText(photos.size()+" / 5 Photos");
        btnAddAttachment.setVisibility(photos.size()<MAX_PHOTOS?View.VISIBLE:View.GONE);
        btnAddAttachment.setEnabled(!isSubmitting);
        for(int i=0;i<photos.size();i+=3){
            LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
            layoutPhotoGrid.addView(row,new LinearLayout.LayoutParams(-1,-2));
            for(int k=0;k<3;k++){
                int index=i+k;
                FrameLayout tile=new FrameLayout(this); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(104),1); lp.setMargins(dp(3),dp(3),dp(3),dp(3)); row.addView(tile,lp);
                if(index>=photos.size())continue;
                Photo photo=photos.get(index);
                ImageView image=new ImageView(this); image.setScaleType(ImageView.ScaleType.CENTER_CROP); image.setImageBitmap(photo.preview); image.setContentDescription("Photo "+(index+1));
                tile.addView(image,new FrameLayout.LayoutParams(-1,-1));
                TextView remove=new TextView(this); remove.setText("×"); remove.setTextSize(23); remove.setTextColor(0xffffffff); remove.setBackgroundColor(0xaa000000); remove.setGravity(android.view.Gravity.CENTER); remove.setContentDescription("Remove photo "+(index+1));
                FrameLayout.LayoutParams rp=new FrameLayout.LayoutParams(dp(40),dp(40),android.view.Gravity.TOP|android.view.Gravity.END); tile.addView(remove,rp);
                remove.setEnabled(!isSubmitting); remove.setOnClickListener(v->{if(!isSubmitting){photos.remove(photo);renderPhotos();}});
            }
        }
    }
    private void showMediaOptions(){
        if(isSubmitting||photos.size()>=MAX_PHOTOS)return;
        BottomSheetDialog dialog=new BottomSheetDialog(this); View sheet=getLayoutInflater().inflate(R.layout.layout_media_options,null); dialog.setContentView(sheet);
        sheet.findViewById(R.id.optionTakePhoto).setOnClickListener(v->{dialog.dismiss();try{cameraLauncher.launch(null);}catch(Exception e){showMessage("Camera unavailable");}});
        sheet.findViewById(R.id.optionGallery).setOnClickListener(v->{dialog.dismiss();try{galleryLauncher.launch(new PickVisualMediaRequest.Builder().setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());}catch(Exception e){showMessage("Gallery unavailable");}});
        sheet.findViewById(R.id.btnCancelMedia).setOnClickListener(v->dialog.dismiss()); dialog.show();
    }
    private void submitReport(){
        if(isSubmitting)return;
        if(!OfflineAccess.require(this,"submit report"))return;
        FirebaseUser user=FirebaseAuth.getInstance().getCurrentUser(); if(user==null){openLoginPage();return;}
        String title=etReportTitle.getText().toString().trim(),location=etLocation.getText().toString().trim(),description=etDescription.getText().toString().trim();
        if(title.isEmpty()||title.length()>150){etReportTitle.setError("Enter a title (1–150 characters)");return;}
        if(!location.matches("Block [A-Z]")){etLocation.setError("Please select a block");return;}
        if(description.length()>2000){etDescription.setError("Maximum 2000 characters");return;}
        if(photos.isEmpty()||photos.size()>MAX_PHOTOS){showMessage("Attach 1–5 photos");return;}
        DocumentReference ref=FirebaseFirestore.getInstance().collection("reports").document();
        Map<String,Object> data=new HashMap<>(); data.put("userId",user.getUid());data.put("title",title);data.put("location",location);data.put("description",description);data.put("status","pending");data.put("createdAt",FieldValue.serverTimestamp());data.put("updatedAt",FieldValue.serverTimestamp());
        setSubmitting(true); uploadNext(ref,data,user.getUid(),new ArrayList<>(photos),new ArrayList<>(),0);
    }
    private void uploadNext(DocumentReference ref, Map<String,Object> data,String uid,List<Photo> selected,List<String> uploaded,int index){
        if(!OfflineAccess.online(this)){cleanupFailure(uploaded,"Cannot submit report. Internet connection lost.");return;}
        if(index==selected.size()){
            data.put("mediaPaths",new ArrayList<>(uploaded)); tvUploadProgress.setText("Saving report...");uploadProgressBar.setIndeterminate(true);
            FirebaseFirestore.getInstance().runTransaction(tx->{tx.set(ref,data);return null;}).addOnSuccessListener(v->{setSubmitting(false);showMessage("Report submitted successfully");finish();})
                .addOnFailureListener(e->{Log.e(TAG,"Firestore submission failed",e);cleanupFailure(uploaded,"Failed to submit report: "+e.getMessage());}); return;
        }
        Photo p=selected.get(index); String path="reports/"+uid+"/"+ref.getId()+"/photo_"+(index+1)+".jpg";
        tvUploadProgress.setText("Uploading photo "+(index+1)+" / "+selected.size());
        storageHelper.uploadPhoto(path,p.uri,p.captured,new FirebaseStorageHelper.UploadCallback(){
            public void onSuccess(String saved){uploaded.add(saved);uploadNext(ref,data,uid,selected,uploaded,index+1);}
            public void onFailure(String error){Log.e(TAG,"Photo upload failed: "+error);List<String> cleanup=new ArrayList<>(uploaded);cleanup.add(path);cleanupFailure(cleanup,"Photo upload failed: "+error);}
            public void onProgress(int percent){uploadProgressBar.setProgress((index*100+percent)/selected.size());}
        });
    }
    private void cleanupFailure(List<String> paths,String message){if(!OfflineAccess.online(this)){setSubmitting(false);showMessage(message+(paths.isEmpty()?"":"; uploaded photo cleanup requires internet"));return;}tvUploadProgress.setText("Cleaning up...");storageHelper.deletePhotos(paths,ok->{setSubmitting(false);showMessage(message+(ok?"":"; evidence cleanup failed"));});}
    private void setSubmitting(boolean active){isSubmitting=active;btnBack.setEnabled(!active);btnSubmitReport.setEnabled(!active);etReportTitle.setEnabled(!active);etLocation.setEnabled(!active);etDescription.setEnabled(!active);layoutUploadProgress.setVisibility(active?View.VISIBLE:View.GONE);uploadProgressBar.setIndeterminate(false);uploadProgressBar.setProgress(0);btnSubmitReport.setText(active?"Submitting...":"Submit Report");renderPhotos();}
    private void openLoginPage(){Intent i=new Intent(this,RoleSelectionActivity.class);i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);startActivity(i);finish();}
    private void showMessage(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
}
