package com.devsage.conversation;

import com.devsage.knowledge.SourceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class ConversationDtos {
    private ConversationDtos() {}

    public record CreateConversationRequest(@Size(max = 200) String title) {}

    public record RenameRequest(@NotBlank @Size(max = 200) String title) {}

    public record AskRequest(@NotBlank @Size(max = 4000) String content) {}

    public record ConversationView(Long id, String title, Instant createdAt, Instant updatedAt) {
        static ConversationView of(Conversation c) {
            return new ConversationView(c.getId(), c.getTitle(), c.getCreatedAt(), c.getUpdatedAt());
        }
    }

    public record SourceView(int citationNo, long chunkId, SourceType sourceType, long sourceId, String title,
                             Integer pageNumber, String snippet, double score, boolean cited) {
        static SourceView of(MessageSource s) {
            return new SourceView(s.getCitationNo(), s.getChunkId(), s.getSourceType(), s.getSourceId(), s.getTitle(),
                    s.getPageNumber(), s.getSnippet(), s.getScore(), s.isCited());
        }
    }

    public record MessageView(Long id, Message.Role role, String content, Boolean grounded, List<String> followUps,
                              List<SourceView> sources, Integer myRating, Long latencyMs, Instant createdAt) {
        static MessageView of(Message m, Integer myRating) {
            return new MessageView(m.getId(), m.getRole(), m.getContent(), m.getGrounded(), m.getFollowUps(),
                    m.getSources().stream().map(SourceView::of).toList(), myRating, m.getLatencyMs(), m.getCreatedAt());
        }
    }

    public record AskResponse(ConversationView conversation, MessageView question, MessageView answer) {}
}
