package my.edu.utar.assignment;

import androidx.appcompat.app.AlertDialog;
import com.google.firebase.storage.StorageException;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.util.List;
import java.util.ArrayList;

import com.google.firebase.storage.FirebaseStorage;


import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;

public class ReportDetailsActivity extends AppCompatActivity {

    public static final String EXTRA_ADMIN_MODE = "adminMode";
    private boolean adminMode, adminVerified, updatingStatus;
    private int accessVersion;
    private View btnUpdateReportStatus;
    private TextView tvReportSubmittedBy;
    public static final String EXTRA_REPORT_ID = "reportId";

    // Report ID
    private String reportId;

    // Current Report
    private FacilityReport currentReport;

    // Header
    private View btnBackReportDetails;

    // Report Information
    private TextView tvDetailsTitle;
    private TextView tvDetailsLocation;
    private TextView tvDetailsDescription;
    private TextView tvDetailsStatus;
    private TextView tvDetailsCreatedAt;
    private TextView tvDetailsUpdatedAt;

    // Display States
    private View scrollReportDetails;
    private View layoutDetailsLoading;
    private View layoutDetailsError;

    private TextView tvDetailsError;
    private View btnRetryDetails;

    // Evidence





    private FirebaseStorage storage;






    private int evidenceRequestId = 0;
    private LinearLayout layoutDetailsPhotoGrid;
    private final List<String> loadedPaths = new ArrayList<>();
    private Dialog activePhotoDialog;

    private static final long MAX_IMAGE_SIZE =
            5L * 1024 * 1024;

    private View layoutDetailsEvidence;

    private TextView tvDetailsEvidenceType;
    private TextView tvEvidenceError;

    private View btnRetryEvidence;

    // Report Actions
    private View layoutDeletingReport;

    private boolean isDeleting = false;

    private View layoutDetailsActions;
    private View btnDeleteReport;

    // Firebase
    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;

    private ListenerRegistration reportListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_report_details);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main),
                (v, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    v.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            systemBars.bottom
                    );

                    return insets;
                });

        // Initialize Firebase
        firebaseAuth = FirebaseAuth.getInstance();

        firestore = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();

        // Initialize UI
        adminMode=getIntent().getBooleanExtra(EXTRA_ADMIN_MODE,false);
        initializeViews();

        setupClickListeners();


        getOnBackPressedDispatcher().addCallback(
                this,
                new androidx.activity.OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        if (isDeleting) {

                            showMessage(
                                    "Deleting report. Please wait."
                            );

                        } else {

                            finish();
                        }
                    }
                }
        );


        // Receive Report ID
        reportId = getIntent().getStringExtra(
                EXTRA_REPORT_ID
        );

        // Check authentication
        if (firebaseAuth.getCurrentUser() == null) {

            openLoginPage();

            return;
        }

        // Validate Report ID
        if (reportId == null
                || reportId.trim().isEmpty()
                || reportId.contains("/")) {

            showErrorState("Invalid report information.");

            btnRetryDetails.setVisibility(View.GONE);

            return;
        }

        showLoadingState();
    }


    // =========================
    // INITIALIZE VIEWS
    // =========================

    private void initializeViews() {
        btnUpdateReportStatus=findViewById(R.id.btnUpdateReportStatus);
        tvReportSubmittedBy=findViewById(R.id.tvReportSubmittedBy);
        layoutDetailsPhotoGrid=findViewById(R.id.layoutDetailsPhotoGrid);

        btnBackReportDetails =
                findViewById(R.id.btnBackReportDetails);

        tvDetailsTitle =
                findViewById(R.id.tvDetailsTitle);

        tvDetailsLocation =
                findViewById(R.id.tvDetailsLocation);

        tvDetailsDescription =
                findViewById(R.id.tvDetailsDescription);

        tvDetailsStatus =
                findViewById(R.id.tvDetailsStatus);

        tvDetailsCreatedAt =
                findViewById(R.id.tvDetailsCreatedAt);

        tvDetailsUpdatedAt =
                findViewById(R.id.tvDetailsUpdatedAt);

        scrollReportDetails =
                findViewById(R.id.scrollReportDetails);

        layoutDetailsLoading =
                findViewById(R.id.layoutDetailsLoading);

        layoutDetailsError =
                findViewById(R.id.layoutDetailsError);

        tvDetailsError =
                findViewById(R.id.tvDetailsError);

        btnRetryDetails =
                findViewById(R.id.btnRetryDetails);

        layoutDetailsEvidence =
                findViewById(R.id.layoutDetailsEvidence);

        tvDetailsEvidenceType =
                findViewById(R.id.tvDetailsEvidenceType);

        tvEvidenceError =
                findViewById(R.id.tvEvidenceError);

        btnRetryEvidence =
                findViewById(R.id.btnRetryEvidence);

        layoutDetailsActions =
                findViewById(R.id.layoutDetailsActions);

        btnDeleteReport =
                findViewById(R.id.btnDeleteReport);


        layoutDeletingReport =
                findViewById(R.id.layoutDeletingReport);

    }

    // =========================
    // CLICK LISTENERS
    // =========================

    private void setupClickListeners() {
        btnBackReportDetails.setOnClickListener(v->finish());
        btnUpdateReportStatus.setOnClickListener(v->chooseStatus());
        findViewById(R.id.btnReportChat).setOnClickListener(v->{if(currentReport!=null&&!isDeleting&&adminVerified)startActivity(new Intent(this,DirectChatActivity.class).putExtra("userId",currentReport.getUserId()));});
        btnRetryDetails.setOnClickListener(v->startReportListener());
        btnDeleteReport.setOnClickListener(v->showDeleteConfirmation());
        btnRetryEvidence.setOnClickListener(v->{if(currentReport!=null){clearEvidence();displayEvidenceInformation(currentReport);}});
    }


    // =========================
    // FIRESTORE REAL-TIME LISTENER
    // =========================

    private void startReportListener() {
        if (!adminMode) { attachReportListener(); return; }
        stopReportListener(); adminVerified=false; currentReport=null; showLoadingState();
        FirebaseUser user=firebaseAuth.getCurrentUser(); if(user==null){openLoginPage();return;}
        int token=++accessVersion;
        firestore.collection("admins").document(user.getUid()).get(OfflineAccess.source(this))
            .addOnSuccessListener(this,d->{if(token!=accessVersion||isFinishing())return; if(!d.exists()){showErrorState("Admin access required.");return;} adminVerified=true;attachReportListener();})
            .addOnFailureListener(this,e->{if(token==accessVersion)showErrorState("Unable to verify admin account. Please retry.");});
    }
    private void attachReportListener() {

        FirebaseUser currentUser =
                firebaseAuth.getCurrentUser();

        if (currentUser == null) {

            openLoginPage();

            return;
        }

        if (reportId == null
                || reportId.trim().isEmpty()
                || reportId.contains("/")) {

            showErrorState("Invalid report information.");

            btnRetryDetails.setVisibility(View.GONE);

            return;
        }

        stopReportListener();

        currentReport = null;

        showLoadingState();

        reportListener = firestore
                .collection("reports")
                .document(reportId)
                .addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE, (document, error) -> {

                    // Handle Firestore Error
                    if (error != null) {

                        currentReport = null;

                        if (error.getCode()
                                == FirebaseFirestoreException
                                .Code.PERMISSION_DENIED) {

                            showErrorState(
                                    "This report is unavailable "
                                            + "or you do not have permission "
                                            + "to access it."
                            );

                        } else {

                            showErrorState(
                                    "Unable to load report. "
                                            + "Please try again."
                            );
                        }

                        return;
                    }

                    if (adminMode && document != null && document.getMetadata().isFromCache() && currentReport == null && OfflineAccess.online(this)) return;
                    // Check whether report exists
                    if (document == null
                            || !document.exists()) {

                        currentReport = null;

                        showErrorState(
                                OfflineAccess.online(this)?"This report is no longer available.":"Report not saved offline. Connect to load it."
                        );

                        return;
                    }

                    // Convert Firestore Document
                    FacilityReport report =
                            FacilityReport.fromDocument(
                                    document
                            );

                    FirebaseUser activeUser =
                            firebaseAuth.getCurrentUser();

                    if (activeUser == null) {

                        openLoginPage();

                        return;
                    }

                    // Verify Report Ownership
                    if (!adminVerified && !activeUser.getUid().equals(
                            report.getUserId()
                    )) {

                        currentReport = null;

                        showErrorState(
                                "You do not have permission "
                                        + "to access this report."
                        );

                        return;
                    }

                    currentReport = report;

                    displayReportDetails(currentReport);

                    showContentState();
                });
    }

    // =========================
    // DISPLAY REPORT INFORMATION
    // =========================

    private void displayReportDetails(
            FacilityReport report
    ) {

        // Report Title
        tvDetailsTitle.setText(
                report.getTitle()
        );

        // Location
        tvDetailsLocation.setText(
                report.getLocation()
        );

        // Description
        String description =
                report.getDescription();

        if (description.trim().isEmpty()) {

            tvDetailsDescription.setText(
                    "No additional description provided."
            );

        } else {

            tvDetailsDescription.setText(
                    description
            );
        }

        // Submission Date
        tvDetailsCreatedAt.setText(
                report.getFormattedCreatedAt()
        );

        // Last Updated Date
        tvDetailsUpdatedAt.setText(
                report.getFormattedUpdatedAt()
        );

        // Status
        displayReportStatus(report);

        // Evidence
        displayEvidenceInformation(report);

        // Delete Permission
        updateReportActions(report);
    }


// =========================
// FULL SCREEN IMAGE
// =========================

    private void showFullImage(Bitmap bitmap) {
        if(bitmap==null || isFinishing() || isDestroyed()) return;
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        activePhotoDialog=dialog;
        ImageView image=new ImageView(this); image.setBackgroundColor(Color.BLACK); image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImageBitmap(bitmap);image.setContentDescription("Evidence photo. Tap to close.");image.setOnClickListener(v->dialog.dismiss());
        dialog.setContentView(image);dialog.show();
        if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,-1);
    }



    // =========================
    // REPORT STATUS
    // =========================

    private void displayReportStatus(
            FacilityReport report
    ) {

        tvDetailsStatus.setText(
                report.getStatusLabel()
        );

        int textColor;
        int backgroundColor;

        switch (report.getStatus()) {

            case "pending":

                textColor = ContextCompat.getColor(
                        this,
                        R.color.pending
                );

                backgroundColor =
                        Color.parseColor("#FFF4DF");

                break;

            case "in_progress":

                textColor = ContextCompat.getColor(
                        this,
                        R.color.in_progress
                );

                backgroundColor =
                        Color.parseColor("#DFEAFE");

                break;

            case "resolved":

                textColor = ContextCompat.getColor(
                        this,
                        R.color.resolved
                );

                backgroundColor =
                        Color.parseColor("#DCFCE7");

                break;

            default:

                textColor = ContextCompat.getColor(
                        this,
                        R.color.text_secondary
                );

                backgroundColor =
                        Color.parseColor("#E2E8F0");

                break;
        }

        tvDetailsStatus.setTextColor(textColor);

        tvDetailsStatus.setBackgroundTintList(
                ColorStateList.valueOf(backgroundColor)
        );
    }

    // =========================
    // EVIDENCE INFORMATION
    // =========================


    private void displayEvidenceInformation(FacilityReport report) {
        layoutDetailsEvidence.setVisibility(View.VISIBLE);
        tvDetailsEvidenceType.setText(report.getEvidenceLabel());
        List<String> paths=report.getMediaPaths();
        if(!paths.isEmpty() && loadedPaths.equals(paths))return;
        clearEvidence(); loadedPaths.addAll(paths);
        if(paths.isEmpty()){tvEvidenceError.setText("No photos attached.");tvEvidenceError.setVisibility(View.VISIBLE);return;}
        int request=evidenceRequestId;
        for(int i=0;i<paths.size();i+=2){
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);layoutDetailsPhotoGrid.addView(row,new LinearLayout.LayoutParams(-1,-2));
            for(int k=0;k<2;k++){
                int index=i+k;
                ImageView image=new ImageView(this);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,Math.round(150*getResources().getDisplayMetrics().density),1);lp.setMargins(4,4,4,4);row.addView(image,lp);
                if(index>=paths.size()){image.setVisibility(View.INVISIBLE);continue;}
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setBackgroundColor(Color.parseColor("#E2E8F0"));image.setImageResource(R.drawable.ic_gallery);image.setContentDescription("Loading photo "+(index+1));
                OfflinePhotoCache.load(this,paths.get(index),MAX_IMAGE_SIZE).addOnSuccessListener(bytes->{
                    if(!isEvidenceRequestValid(request))return;
                    BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);o.inSampleSize=1;while(o.outWidth/o.inSampleSize>1536||o.outHeight/o.inSampleSize>1536)o.inSampleSize*=2;o.inJustDecodeBounds=false;
                    Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
                    if(bitmap==null){photoLoadFailed(image,request);return;}
                    image.setImageBitmap(bitmap);image.setContentDescription("Evidence photo. Tap to enlarge.");image.setOnClickListener(v->showFullImage(bitmap));
                }).addOnFailureListener(e->photoLoadFailed(image,request));
            }
        }
    }
    private void photoLoadFailed(ImageView image,int request){
        if(!isEvidenceRequestValid(request))return;
        image.setContentDescription("Photo unavailable");tvEvidenceError.setText(OfflineAccess.online(this)?"Some photos could not be loaded.":"Some photos are not saved offline.");tvEvidenceError.setVisibility(View.VISIBLE);btnRetryEvidence.setVisibility(View.VISIBLE);
    }



    // =========================
    // REPORT ACTIONS
    // =========================

    private void updateReportActions(
            FacilityReport report
    ) {

        findViewById(R.id.btnReportChat).setVisibility(adminVerified?View.VISIBLE:View.GONE);
        if (adminMode && adminVerified) {
            layoutDetailsActions.setVisibility(View.VISIBLE);
            btnDeleteReport.setVisibility(View.VISIBLE);
            findViewById(R.id.tvDeleteReportHint).setVisibility(View.GONE);
            btnUpdateReportStatus.setVisibility(View.VISIBLE);
            btnUpdateReportStatus.setEnabled(!updatingStatus);
            tvReportSubmittedBy.setVisibility(View.VISIBLE);
            tvReportSubmittedBy.setText("Submitted by: Loading...");
            final String uid=report.getUserId();
            firestore.collection("users").document(uid).get().addOnSuccessListener(this,d->{
                if(currentReport==null||!uid.equals(currentReport.getUserId())||!adminVerified)return;
                String n=d.getString("name"), email=d.getString("email");
                tvReportSubmittedBy.setText("Submitted by: "+(n==null?uid:n)+(email==null?"":"\n"+email));
            }).addOnFailureListener(this,e->{if(currentReport!=null&&uid.equals(currentReport.getUserId()))tvReportSubmittedBy.setText("Submitted by: "+uid);});
            return;
        }
        layoutDetailsActions.setVisibility(View.VISIBLE);
        btnDeleteReport.setVisibility(report.isPending()?View.VISIBLE:View.GONE);
        findViewById(R.id.tvDeleteReportHint).setVisibility(report.isPending()?View.VISIBLE:View.GONE);

    }

    // =========================
    // LOADING STATE
    // =========================

    private void showLoadingState() {

        layoutDetailsLoading.setVisibility(
                View.VISIBLE
        );

        scrollReportDetails.setVisibility(
                View.GONE
        );

        layoutDetailsError.setVisibility(
                View.GONE
        );
    }

    // =========================
    // CONTENT STATE
    // =========================

    private void showContentState() {

        layoutDetailsLoading.setVisibility(
                View.GONE
        );

        layoutDetailsError.setVisibility(
                View.GONE
        );

        scrollReportDetails.setVisibility(
                View.VISIBLE
        );
    }

    // =========================
    // ERROR STATE
    // =========================

    private void showErrorState(
            String message
    ) {

        clearEvidence();

        layoutDetailsLoading.setVisibility(
                View.GONE
        );

        scrollReportDetails.setVisibility(
                View.GONE
        );

        layoutDetailsActions.setVisibility(
                View.GONE
        );

        layoutDetailsError.setVisibility(
                View.VISIBLE
        );

        tvDetailsError.setText(message);
    }

    // =========================
    // LOGIN NAVIGATION
    // =========================

    private void openLoginPage() {

        Intent intent = new Intent(
                this,
                RoleSelectionActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    // =========================
    // ACTIVITY LIFECYCLE
    // =========================

    @Override
    protected void onStart() {

        super.onStart();

        if (isDeleting || updatingStatus) {
            return;
        }

        if (isFinishing()) {
            return;
        }

        if (firebaseAuth.getCurrentUser() == null) {

            openLoginPage();

            return;
        }

        if (reportId != null
                && !reportId.trim().isEmpty()
                && !reportId.contains("/")) {

            startReportListener();
        }
    }

    @Override
    protected void onStop() {
        accessVersion++; adminVerified=false;
        stopReportListener();

        clearEvidence();

        super.onStop();
    }


    private void stopReportListener() {

        if (reportListener != null) {

            reportListener.remove();

            reportListener = null;
        }
    }

    // =========================
    // TOAST MESSAGE
    // =========================

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }


    // =========================
    // =========================




    // =========================
    // =========================





// =========================
// EVIDENCE LOADING STATE
// =========================




    // =========================
    // VALIDATE EVIDENCE REQUEST
    // =========================

    private boolean isEvidenceRequestValid(
            int requestId
    ) {

        return requestId == evidenceRequestId
                && !isFinishing()
                && !isDestroyed();
    }


    // =========================
    // CLEAR EVIDENCE
    // =========================

    private void clearEvidence(){
        evidenceRequestId++; loadedPaths.clear();
        if(activePhotoDialog!=null){activePhotoDialog.dismiss();activePhotoDialog=null;}
        if(layoutDetailsPhotoGrid!=null)layoutDetailsPhotoGrid.removeAllViews();
        if(tvEvidenceError!=null)tvEvidenceError.setVisibility(View.GONE);
        if(btnRetryEvidence!=null)btnRetryEvidence.setVisibility(View.GONE);
    }



    // =========================
    // DELETE CONFIRMATION
    // =========================

    private void showDeleteConfirmation() {

        if (isDeleting || updatingStatus) {
            return;
        }

        if (currentReport == null) {

            showMessage("Report unavailable");

            return;
        }

        if (!adminVerified && !currentReport.isPending()) {

            showMessage(
                    "Only pending reports can be deleted"
            );

            return;
        }

        AlertDialog dialog =
                new AlertDialog.Builder(this)

                        .setTitle("Delete Report?")

                        .setMessage(
                                "Are you sure you want to delete "
                                        + "this report and attached evidence? "
                                        + "This action cannot be undone."
                        )

                        .setNegativeButton(
                                "Cancel",
                                (d, which) -> d.dismiss()
                        )

                        .setPositiveButton(
                                "Delete",
                                (d, which) -> deleteReport()
                        )

                        .create();

        dialog.show();

        dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
        ).setTextColor(
                ContextCompat.getColor(
                        this,
                        R.color.danger
                )
        );
    }



    // =========================
    // DELETE REPORT
    // =========================

    private void deleteReport() {
        if(!OfflineAccess.require(this,"delete report"))return;

        if (isDeleting || updatingStatus) {
            return;
        }

        FirebaseUser currentUser =
                firebaseAuth.getCurrentUser();

        if (currentUser == null) {

            openLoginPage();

            return;
        }

        if (currentReport == null) {

            showMessage("Report unavailable");

            return;
        }

        // Verify ownership
        if (!adminVerified && !currentUser.getUid().equals(
                currentReport.getUserId()
        )) {

            showMessage(
                    "You cannot delete this report"
            );

            return;
        }

        // Check report status
        if (!adminVerified && !currentReport.isPending()) {

            showMessage(
                    "Only pending reports can be deleted"
            );

            return;
        }

        // Save report information before deleting
        String deletingReportId =
                currentReport.getReportId();

        List<String> mediaPaths = currentReport.getEvidencePathsForDeletion();

        // Display deleting state
        setDeletingState(true);

        // Stop listener temporarily
        stopReportListener();

        // Clear evidence
        clearEvidence();

        // Delete Firestore document first
        firestore.runTransaction(tx->{tx.delete(firestore.collection("reports").document(deletingReportId));return null;})
                .addOnSuccessListener(unused -> {

                    // Firestore deletion successful
                    deleteReportEvidence(mediaPaths);
                })
                .addOnFailureListener(e -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    setDeletingState(false);

                    if (e instanceof FirebaseFirestoreException
                            && ((FirebaseFirestoreException) e)
                            .getCode()
                            == FirebaseFirestoreException
                            .Code.PERMISSION_DENIED) {

                        showMessage(
                                "This report can no longer be deleted"
                        );

                    } else {

                        showMessage(
                                "Unable to delete report. Please try again."
                        );
                    }

                    // Reload latest report information
                    startReportListener();
                });
    }


    // =========================
    // DELETE STORAGE EVIDENCE
    // =========================

    private void deleteReportEvidence(List<String> paths){
        new FirebaseStorageHelper(this).deletePhotos(paths,ok->{
            if(isFinishing()||isDestroyed())return;
            if(ok)finishReportDeletion();
            else {setDeletingState(false);showMessage("Report deleted, but evidence cleanup failed");finish();}
        });
    }



// =========================
// DELETING STATE
// =========================

    private void setDeletingState(
            boolean deleting
    ) {

        isDeleting = deleting;

        btnDeleteReport.setEnabled(!deleting);
        btnUpdateReportStatus.setEnabled(!deleting);
        findViewById(R.id.btnReportChat).setEnabled(!deleting);

        btnBackReportDetails.setEnabled(!deleting);

        btnRetryDetails.setEnabled(!deleting);

        btnRetryEvidence.setEnabled(!deleting);

        btnDeleteReport.setAlpha(
                deleting ? 0.5f : 1.0f
        );

        layoutDeletingReport.setVisibility(
                deleting
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    // =========================
    // DELETE SUCCESS
    // =========================

    private void chooseStatus(){
        if(!adminVerified||currentReport==null||updatingStatus||isDeleting)return;
        String[] labels={"Pending","In Progress","Resolved","Cancelled"}; String[] values={"pending","in_progress","resolved","cancelled"};
        String old=currentReport.getStatus(); int selected=java.util.Arrays.asList(values).indexOf(old);
        new AlertDialog.Builder(this).setTitle("Update Report Status").setSingleChoiceItems(labels,selected,(dialog,which)->{
            dialog.dismiss(); if(!values[which].equals(old))new AlertDialog.Builder(this).setTitle("Confirm status update").setMessage("Change status to "+labels[which]+"?").setNegativeButton("Cancel",null).setPositiveButton("Update",(d,w)->saveStatus(values[which])).show();
        }).setNegativeButton("Cancel",null).show();
    }
    private void saveStatus(String status){
        if(!OfflineAccess.require(this,"update status"))return;
        if(!adminVerified||currentReport==null||updatingStatus||isDeleting)return;
        updatingStatus=true;btnUpdateReportStatus.setEnabled(false);
        firestore.runTransaction(tx->{tx.update(firestore.collection("reports").document(reportId),"status",status,"updatedAt",com.google.firebase.firestore.FieldValue.serverTimestamp());return null;})
          .addOnSuccessListener(v->{updatingStatus=false;if(!isDestroyed()){btnUpdateReportStatus.setEnabled(true);showMessage("Status updated successfully");}})
          .addOnFailureListener(e->{updatingStatus=false;if(!isDestroyed()){btnUpdateReportStatus.setEnabled(true);showMessage("Unable to update status: "+e.getMessage());}});
    }
    private void finishReportDeletion() {

        if (isFinishing() || isDestroyed()) {
            return;
        }

        setDeletingState(false);

        showMessage(
                "Report deleted successfully"
        );

        finish();
    }



}
