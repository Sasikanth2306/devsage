package com.devsage.incident;

import com.devsage.conversation.Conversation;
import com.devsage.security.Visibility;
import com.devsage.user.User;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "incidents")
public class Incident {

    public enum Severity { SEV1, SEV2, SEV3, SEV4 }

    public enum Status { OPEN, INVESTIGATING, RESOLVED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 100)
    private String service;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.OPEN;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(columnDefinition = "text")
    private String symptoms;

    @Column(name = "root_cause", columnDefinition = "text")
    private String rootCause;

    @Column(columnDefinition = "text")
    private String resolution;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Visibility visibility;

    private String team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversation_id")
    private Conversation conversation;

    @Column(name = "indexed_at")
    private Instant indexedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected Incident() {}

    public Incident(String title, String service, Severity severity, String errorMessage, String symptoms,
                    Visibility visibility, String team, User createdBy, Conversation conversation) {
        this.title = title;
        this.service = service;
        this.severity = severity;
        this.errorMessage = errorMessage;
        this.symptoms = symptoms;
        this.visibility = visibility;
        this.team = team;
        this.createdBy = createdBy;
        this.conversation = conversation;
    }

    @PreUpdate
    void touch() { updatedAt = Instant.now(); }

    public void setStatus(Status status) {
        if (status == Status.RESOLVED && this.status != Status.RESOLVED) resolvedAt = Instant.now();
        if (status != Status.RESOLVED) resolvedAt = null;
        this.status = status;
    }

    /** Text that gets embedded so future troubleshooting can find this incident. */
    public String toKnowledgeText() {
        StringBuilder sb = new StringBuilder()
                .append("Incident #").append(id).append(": ").append(title).append('\n')
                .append("Service: ").append(service).append(" | Severity: ").append(severity)
                .append(" | Status: ").append(status).append('\n');
        append(sb, "Error", errorMessage);
        append(sb, "Symptoms", symptoms);
        append(sb, "Root cause", rootCause);
        append(sb, "Resolution", resolution);
        return sb.toString().strip();
    }

    private static void append(StringBuilder sb, String label, String value) {
        if (value != null && !value.isBlank()) sb.append(label).append(": ").append(value.strip()).append('\n');
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getService() { return service; }
    public Severity getSeverity() { return severity; }
    public Status getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public String getSymptoms() { return symptoms; }
    public String getRootCause() { return rootCause; }
    public String getResolution() { return resolution; }
    public Visibility getVisibility() { return visibility; }
    public String getTeam() { return team; }
    public User getCreatedBy() { return createdBy; }
    public Conversation getConversation() { return conversation; }
    public Instant getIndexedAt() { return indexedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getResolvedAt() { return resolvedAt; }

    public void setTitle(String title) { this.title = title; }
    public void setService(String service) { this.service = service; }
    public void setSeverity(Severity severity) { this.severity = severity; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public void setSymptoms(String symptoms) { this.symptoms = symptoms; }
    public void setRootCause(String rootCause) { this.rootCause = rootCause; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public void setIndexedAt(Instant indexedAt) { this.indexedAt = indexedAt; }
}
