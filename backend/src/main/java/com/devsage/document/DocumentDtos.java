package com.devsage.document;

import com.devsage.security.Visibility;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class DocumentDtos {
    private DocumentDtos() {}

    public record DocumentView(Long id, String title, String filename, String contentType, long sizeBytes,
                               Visibility visibility, String team, String ownerUsername, DocumentStatus status,
                               String errorMessage, int attempts, int pageCount, int chunkCount,
                               Instant createdAt, Instant processedAt) {
        static DocumentView of(Document d) {
            return new DocumentView(d.getId(), d.getTitle(), d.getFilename(), d.getContentType(), d.getSizeBytes(),
                    d.getVisibility(), d.getTeam(), d.getOwner().getUsername(), d.getStatus(), d.getErrorMessage(),
                    d.getAttempts(), d.getPageCount(), d.getChunkCount(), d.getCreatedAt(), d.getProcessedAt());
        }
    }

    public record StatusView(Long id, DocumentStatus status, int attempts, String errorMessage, int chunkCount,
                             Instant nextAttemptAt, Instant processedAt) {
        static StatusView of(Document d) {
            return new StatusView(d.getId(), d.getStatus(), d.getAttempts(), d.getErrorMessage(), d.getChunkCount(),
                    d.getNextAttemptAt(), d.getProcessedAt());
        }
    }

    public record UpdateAccessRequest(@Size(max = 255) String title, @NotNull Visibility visibility,
                                      @Size(max = 50) String team) {}
}
