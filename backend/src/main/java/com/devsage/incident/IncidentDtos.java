package com.devsage.incident;

import com.devsage.knowledge.SourceType;
import com.devsage.security.Visibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class IncidentDtos {
    private IncidentDtos() {}

    public record CreateIncidentRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 100) String service,
            @NotNull Incident.Severity severity,
            @Size(max = 10000) String errorMessage,
            @Size(max = 10000) String symptoms,
            Visibility visibility,
            Long conversationId) {}

    public record UpdateIncidentRequest(
            @Size(max = 200) String title,
            Incident.Severity severity,
            Incident.Status status,
            @Size(max = 10000) String symptoms,
            @Size(max = 10000) String rootCause,
            @Size(max = 10000) String resolution) {}

    public record IncidentView(Long id, String title, String service, Incident.Severity severity,
                               Incident.Status status, String errorMessage, String symptoms, String rootCause,
                               String resolution, Visibility visibility, String team, String createdBy,
                               Long conversationId, Instant createdAt, Instant updatedAt, Instant resolvedAt) {
        static IncidentView of(Incident i) {
            return new IncidentView(i.getId(), i.getTitle(), i.getService(), i.getSeverity(), i.getStatus(),
                    i.getErrorMessage(), i.getSymptoms(), i.getRootCause(), i.getResolution(), i.getVisibility(),
                    i.getTeam(), i.getCreatedBy().getUsername(),
                    i.getConversation() == null ? null : i.getConversation().getId(),
                    i.getCreatedAt(), i.getUpdatedAt(), i.getResolvedAt());
        }
    }

    // --- troubleshooting ---

    public record TroubleshootRequest(
            @NotBlank @Size(max = 4000) String errorMessage,
            @Size(max = 100) String service,
            @Size(max = 50) String environment,
            @Size(max = 2000) String recentChanges) {}

    public record Cause(String description, List<Integer> citations) {}

    public record Step(String title, String detail, List<Integer> citations) {}

    /** Shape the model is asked to produce. */
    public record PlanDraft(String summary, List<Cause> likelyCauses, List<Step> steps, String escalation) {}

    public record PlanSource(int citationNo, SourceType sourceType, long sourceId, String title, Integer pageNumber,
                             String snippet, double score) {}

    public record SimilarIncident(Long id, String title, String service, Incident.Severity severity,
                                  Incident.Status status, String resolution, double similarity) {}

    public record TroubleshootResponse(boolean grounded, String summary, List<Cause> likelyCauses, List<Step> steps,
                                       String escalation, List<PlanSource> sources,
                                       List<SimilarIncident> similarIncidents, long latencyMs) {}
}
