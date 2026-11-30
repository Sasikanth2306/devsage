package com.devsage.feedback;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class FeedbackDtos {
    private FeedbackDtos() {}

    public enum Rating { UP, DOWN }

    public record FeedbackRequest(@NotNull Long messageId, @NotNull Rating rating, Feedback.Reason reason,
                                  @Size(max = 2000) String comment) {}

    public record FeedbackView(Long id, Long messageId, Rating rating, Feedback.Reason reason, String comment,
                               Instant createdAt) {
        static FeedbackView of(Feedback f) {
            return new FeedbackView(f.getId(), f.getMessage().getId(), f.getRating() > 0 ? Rating.UP : Rating.DOWN,
                    f.getReason(), f.getComment(), f.getCreatedAt());
        }
    }

    public record NegativeExample(Long messageId, String answerExcerpt, Feedback.Reason reason, String comment,
                                  Instant createdAt) {}

    public record FeedbackSummary(long answers, long groundedAnswers, double groundedRate, long ratings,
                                  long helpful, long notHelpful, double satisfactionRate,
                                  Map<Feedback.Reason, Long> negativeReasons, List<NegativeExample> recentNegative) {}
}
