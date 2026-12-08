package my.edu.utar.assignment;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;

public class FacilityReport {

    // Report Information
    private String reportId;
    private String userId;
    private String title;
    private String location;
    private String description;

    // Evidence Information
    private String mediaType;
    private String mediaPath;
    private final List<String> mediaPaths = new ArrayList<>();

    // Report Status
    private String status;

    // Date and Time
    private Timestamp createdAt;
    private Timestamp updatedAt;

    // Empty Constructor
    public FacilityReport() {
    }

    // Full Constructor
    public FacilityReport(
            String reportId,
            String userId,
            String title,
            String location,
            String description,
            String mediaType,
            String mediaPath,
            String status,
            Timestamp createdAt,
            Timestamp updatedAt
    ) {

        this.reportId = reportId;
        this.userId = userId;
        this.title = title;
        this.location = location;
        this.description = description;
        this.mediaType = mediaType;
        this.mediaPath = mediaPath;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    // =========================
    // CONVERT FIRESTORE DOCUMENT
    // =========================

    public static FacilityReport fromDocument(
            DocumentSnapshot document
    ) {

        FacilityReport report = new FacilityReport(

                document.getId(),

                document.getString("userId"),

                document.getString("title"),

                document.getString("location"),

                document.getString("description"),

                document.getString("mediaType"),

                document.getString("mediaPath"),

                document.getString("status"),

                document.getTimestamp("createdAt"),

                document.getTimestamp("updatedAt")
        );
        Object paths = document.get("mediaPaths");
        if (paths instanceof List) {
            for (Object path : (List<?>) paths) if (path instanceof String && !((String) path).isEmpty() && report.mediaPaths.size() < 5) report.mediaPaths.add((String) path);
        } else if ("image".equals(report.mediaType) && report.mediaPath != null && !report.mediaPath.isEmpty()) {
            report.mediaPaths.add(report.mediaPath);
        }
        return report;
    }

    // =========================
    // GETTERS
    // =========================

    public String getReportId() {
        return reportId;
    }

    public String getUserId() {
        return userId;
    }

    public String getTitle() {
        return title == null || title.isEmpty()
                ? "Untitled Report"
                : title;
    }

    public String getLocation() {
        return location == null || location.isEmpty()
                ? "Location not provided"
                : location;
    }

    public String getDescription() {
        return description == null
                ? ""
                : description;
    }




    public String getMediaPath() { return mediaPaths.isEmpty() ? "" : mediaPaths.get(0); }
    public List<String> getMediaPaths() { return Collections.unmodifiableList(mediaPaths); }
    public List<String> getEvidencePathsForDeletion() {
        List<String> paths = new ArrayList<>(mediaPaths);
        if (mediaPath != null && !mediaPath.isEmpty() && !paths.contains(mediaPath)) paths.add(mediaPath);
        return paths;
    }


    public String getStatus() {
        return status == null
                ? "unknown"
                : status;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    // =========================
    // REPORT STATUS
    // =========================

    public String getStatusLabel() {

        switch (getStatus()) {

            case "pending":
                return "Pending";

            case "in_progress":
                return "In Progress";

            case "cancelled":
                return "Cancelled";

            case "resolved":
                return "Resolved";

            default:
                return "Unknown";
        }
    }

    public boolean isPending() {
        return "pending".equals(getStatus());
    }

    public boolean isInProgress() {
        return "in_progress".equals(getStatus());
    }

    public boolean isResolved() {
        return "resolved".equals(getStatus());
    }

    // =========================
    // EVIDENCE TYPE
    // =========================

    public boolean hasEvidence() { return !mediaPaths.isEmpty(); }








    public String getEvidenceLabel() { int n=mediaPaths.size(); return n==0?"No Photos":n==1?"1 Photo":n+" Photos"; }


    // =========================
    // DATE FORMATTING
    // =========================

    public String getFormattedCreatedAt() {

        return formatTimestamp(createdAt);
    }

    public String getFormattedUpdatedAt() {

        return formatTimestamp(updatedAt);
    }

    private String formatTimestamp(
            Timestamp timestamp
    ) {

        if (timestamp == null) {
            return "Date unavailable";
        }

        SimpleDateFormat dateFormat =
                new SimpleDateFormat(
                        "dd MMM yyyy, h:mm a",
                        Locale.ENGLISH
                );

        return dateFormat.format(
                timestamp.toDate()
        );
    }

    // =========================
    // SORTING SUPPORT
    // =========================

    public long getCreatedAtMillis() {

        if (createdAt == null) {
            return 0;
        }

        return createdAt.toDate().getTime();
    }
}
