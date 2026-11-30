package com.devsage.document;

import com.devsage.security.Visibility;
import com.devsage.user.User;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "documents")
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String filename;

    @Column(name = "content_type")
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(nullable = false, length = 64)
    private String sha256;

    @Column(name = "storage_path", nullable = false)
    private String storagePath;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Visibility visibility;

    private String team;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DocumentStatus status = DocumentStatus.PENDING;

    @Column(name = "error_message")
    private String errorMessage;

    private int attempts;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "processing_started_at")
    private Instant processingStartedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(name = "page_count")
    private int pageCount;

    @Column(name = "chunk_count")
    private int chunkCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Document() {}

    public Document(User owner, String title, String filename, String contentType, long sizeBytes, String sha256,
                    String storagePath, Visibility visibility, String team) {
        this.owner = owner;
        this.title = title;
        this.filename = filename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.sha256 = sha256;
        this.storagePath = storagePath;
        this.visibility = visibility;
        this.team = team;
    }

    @PreUpdate
    void touch() { updatedAt = Instant.now(); }

    public void markReady(int pages, int chunks) {
        status = DocumentStatus.READY;
        pageCount = pages;
        chunkCount = chunks;
        errorMessage = null;
        nextAttemptAt = null;
        processedAt = Instant.now();
    }

    /** Records a failed attempt: retry later with exponential backoff, or give up after maxAttempts. */
    public void markAttemptFailed(String error, int maxAttempts, java.time.Duration backoff) {
        attempts++;
        errorMessage = error == null ? "Processing failed" : error.substring(0, Math.min(error.length(), 1000));
        if (attempts >= maxAttempts) {
            status = DocumentStatus.FAILED;
            nextAttemptAt = null;
        } else {
            status = DocumentStatus.PENDING;
            nextAttemptAt = Instant.now().plus(backoff.multipliedBy(1L << (attempts - 1)));
        }
    }

    public void resetForRetry() {
        status = DocumentStatus.PENDING;
        attempts = 0;
        errorMessage = null;
        nextAttemptAt = null;
    }

    public Long getId() { return id; }
    public User getOwner() { return owner; }
    public String getTitle() { return title; }
    public String getFilename() { return filename; }
    public String getContentType() { return contentType; }
    public long getSizeBytes() { return sizeBytes; }
    public String getSha256() { return sha256; }
    public String getStoragePath() { return storagePath; }
    public Visibility getVisibility() { return visibility; }
    public String getTeam() { return team; }
    public DocumentStatus getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public int getAttempts() { return attempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getProcessedAt() { return processedAt; }
    public int getPageCount() { return pageCount; }
    public int getChunkCount() { return chunkCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setTitle(String title) { this.title = title; }
    public void setVisibility(Visibility visibility) { this.visibility = visibility; }
    public void setTeam(String team) { this.team = team; }
}
