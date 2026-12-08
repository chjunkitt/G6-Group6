package my.edu.utar.assignment;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.storage.FirebaseStorage;

import java.util.ArrayList;
import java.util.List;

public class FacilityReportAdapter extends
        RecyclerView.Adapter<FacilityReportAdapter.ReportViewHolder> {

    private final Context context;

    private final List<FacilityReport> reportList =
            new ArrayList<>();

    private final FirebaseStorage storage;

    private final OnReportClickListener clickListener;

    private static final long MAX_IMAGE_SIZE =
            5L * 1024 * 1024;

    // Image Cache
    private final LruCache<String, Bitmap> imageCache =
            new LruCache<String, Bitmap>(8 * 1024 * 1024) {

                @Override
                protected int sizeOf(
                        String key,
                        Bitmap bitmap
                ) {

                    return bitmap.getByteCount();
                }
            };

    // Report Click Listener
    public interface OnReportClickListener {

        void onReportClick(FacilityReport report);
    }

    // Constructor
    public FacilityReportAdapter(
            Context context,
            OnReportClickListener clickListener
    ) {

        this.context = context;

        this.clickListener = clickListener;

        this.storage = FirebaseStorage.getInstance();
    }

    // =========================
    // UPDATE REPORT LIST
    // =========================

    public void setReports(
            List<FacilityReport> reports
    ) {

        reportList.clear();

        if (reports != null) {

            reportList.addAll(reports);
        }

        notifyDataSetChanged();
    }

    // =========================
    // CREATE REPORT CARD
    // =========================

    @NonNull
    @Override
    public ReportViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {

        View view = LayoutInflater.from(
                parent.getContext()
        ).inflate(
                R.layout.item_facility_report,
                parent,
                false
        );

        return new ReportViewHolder(view);
    }

    // =========================
    // BIND REPORT INFORMATION
    // =========================

    @Override
    public void onBindViewHolder(
            @NonNull ReportViewHolder holder,
            int position
    ) {

        FacilityReport report =
                reportList.get(position);

        holder.boundReportId = report.getReportId();

        // Report Title
        holder.tvReportTitle.setText(
                report.getTitle()
        );

        // Location
        holder.tvReportLocation.setText(
                report.getLocation()
        );

        // Submission Date
        holder.tvReportDate.setText(
                report.getFormattedCreatedAt()
        );

        // Evidence Type
        holder.tvEvidenceType.setText(
                report.getEvidenceLabel()
        );

        // Report Status
        setupReportStatus(holder, report);

        // Evidence Preview
        setupEvidencePreview(holder, report);

        // Click Report Card
        holder.itemView.setOnClickListener(v -> {

            int adapterPosition =
                    holder.getBindingAdapterPosition();

            if (adapterPosition
                    != RecyclerView.NO_POSITION
                    && clickListener != null) {

                clickListener.onReportClick(
                        reportList.get(adapterPosition)
                );
            }
        });
    }

    // =========================
    // REPORT STATUS COLOUR
    // =========================

    private void setupReportStatus(
            ReportViewHolder holder,
            FacilityReport report
    ) {

        holder.tvReportStatus.setText(
                report.getStatusLabel()
        );

        int textColor;
        int backgroundColor;

        switch (report.getStatus()) {

            case "pending":

                textColor = ContextCompat.getColor(
                        context,
                        R.color.pending
                );

                backgroundColor =
                        Color.parseColor("#FFF4DF");

                break;

            case "in_progress":

                textColor = ContextCompat.getColor(
                        context,
                        R.color.in_progress
                );

                backgroundColor =
                        Color.parseColor("#DFEAFE");

                break;

            case "resolved":

                textColor = ContextCompat.getColor(
                        context,
                        R.color.resolved
                );

                backgroundColor =
                        Color.parseColor("#DCFCE7");

                break;

            default:

                textColor = ContextCompat.getColor(
                        context,
                        R.color.text_secondary
                );

                backgroundColor =
                        Color.parseColor("#E2E8F0");

                break;
        }

        holder.tvReportStatus.setTextColor(textColor);

        holder.tvReportStatus.setBackgroundTintList(
                ColorStateList.valueOf(
                        backgroundColor
                )
        );
    }

    // =========================
    // EVIDENCE PREVIEW
    // =========================

    private void setupEvidencePreview(ReportViewHolder holder, FacilityReport report) {
        holder.ivReportEvidence.setImageDrawable(null);
        holder.ivReportEvidence.setVisibility(View.GONE);
        holder.ivEvidencePlaceholder.setVisibility(View.VISIBLE);
        holder.ivEvidencePlaceholder.setImageResource(R.drawable.ic_gallery);
        holder.tvEvidenceType.setText(report.getEvidenceLabel());
        if (report.hasEvidence()) loadReportImage(holder, report);
    }


    // =========================
    // LOAD IMAGE FROM STORAGE
    // =========================

    private void loadReportImage(
            ReportViewHolder holder,
            FacilityReport report
    ) {

        String mediaPath =
                report.getMediaPath();

        String reportId =
                report.getReportId();

        if (mediaPath.isEmpty()) {
            return;
        }

        // Check Image Cache
        Bitmap cachedBitmap =
                imageCache.get(mediaPath);

        if (cachedBitmap != null) {

            showReportImage(
                    holder,
                    cachedBitmap
            );

            return;
        }

        // Download using Firebase Storage SDK
        OfflinePhotoCache.load(context,mediaPath,MAX_IMAGE_SIZE)
                .addOnSuccessListener(bytes -> {

                    Bitmap bitmap =
                            decodeThumbnail(bytes);

                    if (bitmap == null) {
                        return;
                    }

                    // Save thumbnail to cache
                    imageCache.put(
                            mediaPath,
                            bitmap
                    );

                    // Prevent incorrect image appearing
                    // in a recycled Report Card
                    if (reportId.equals(
                            holder.boundReportId
                    )) {

                        showReportImage(
                                holder,
                                bitmap
                        );
                    }
                })
                .addOnFailureListener(e -> {

                    if (reportId.equals(
                            holder.boundReportId
                    )) {

                        holder.ivReportEvidence
                                .setVisibility(
                                        View.GONE
                                );

                        holder.ivEvidencePlaceholder
                                .setVisibility(
                                        View.VISIBLE
                                );

                        holder.tvEvidenceType.setText(
                                "Photo unavailable"
                        );
                    }
                });
    }

    // =========================
    // CREATE IMAGE THUMBNAIL
    // =========================

    private Bitmap decodeThumbnail(byte[] bytes) {

        BitmapFactory.Options options =
                new BitmapFactory.Options();

        options.inJustDecodeBounds = true;

        BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.length,
                options
        );

        if (options.outWidth <= 0
                || options.outHeight <= 0) {

            return null;
        }

        int sampleSize = 1;

        while (
                options.outWidth / sampleSize > 512
                        || options.outHeight / sampleSize > 512
        ) {

            sampleSize *= 2;
        }

        options.inJustDecodeBounds = false;

        options.inSampleSize = sampleSize;

        return BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.length,
                options
        );
    }

    // Display downloaded image
    private void showReportImage(
            ReportViewHolder holder,
            Bitmap bitmap
    ) {

        holder.ivReportEvidence.setImageBitmap(
                bitmap
        );

        holder.ivReportEvidence.setVisibility(
                View.VISIBLE
        );

        holder.ivEvidencePlaceholder.setVisibility(
                View.GONE
        );

        
    }

    // =========================
    // RECYCLE VIEW HOLDER
    // =========================

    @Override
    public void onViewRecycled(
            @NonNull ReportViewHolder holder
    ) {

        holder.boundReportId = null;

        holder.ivReportEvidence.setImageDrawable(null);

        holder.itemView.setOnClickListener(null);

        super.onViewRecycled(holder);
    }

    // =========================
    // REPORT COUNT
    // =========================

    @Override
    public int getItemCount() {

        return reportList.size();
    }

    // =========================
    // VIEW HOLDER
    // =========================

    public static class ReportViewHolder
            extends RecyclerView.ViewHolder {

        ImageView ivReportEvidence;
        ImageView ivEvidencePlaceholder;

        TextView tvEvidenceType;
        TextView tvReportTitle;
        TextView tvReportLocation;
        TextView tvReportStatus;
        TextView tvReportDate;

        String boundReportId;

        public ReportViewHolder(
                @NonNull View itemView
        ) {

            super(itemView);

            ivReportEvidence =
                    itemView.findViewById(
                            R.id.ivReportEvidence
                    );

            ivEvidencePlaceholder =
                    itemView.findViewById(
                            R.id.ivEvidencePlaceholder
                    );

            tvEvidenceType =
                    itemView.findViewById(
                            R.id.tvEvidenceType
                    );

            tvReportTitle =
                    itemView.findViewById(
                            R.id.tvReportTitle
                    );

            tvReportLocation =
                    itemView.findViewById(
                            R.id.tvReportLocation
                    );

            tvReportStatus =
                    itemView.findViewById(
                            R.id.tvReportStatus
                    );

            tvReportDate =
                    itemView.findViewById(
                            R.id.tvReportDate
                    );
        }
    }
}
