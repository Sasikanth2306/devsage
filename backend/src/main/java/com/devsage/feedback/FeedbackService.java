package com.devsage.feedback;

import com.devsage.common.ApiException;
import com.devsage.conversation.Message;
import com.devsage.conversation.MessageRepository;
import com.devsage.feedback.FeedbackDtos.*;
import com.devsage.security.AuthUser;
import com.devsage.user.UserRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.Map;

@Service
public class FeedbackService {

    private final FeedbackRepository feedback;
    private final MessageRepository messages;
    private final UserRepository users;

    public FeedbackService(FeedbackRepository feedback, MessageRepository messages, UserRepository users) {
        this.feedback = feedback;
        this.messages = messages;
        this.users = users;
    }

    /** One rating per user per answer; submitting again updates it. */
    @Transactional
    public FeedbackView submit(AuthUser me, FeedbackRequest req) {
        Message m = messages.findById(req.messageId()).orElseThrow(() -> ApiException.notFound("Message"));
        if (!m.getConversation().getOwner().getId().equals(me.id())) throw ApiException.notFound("Message");
        if (m.getRole() != Message.Role.ASSISTANT) throw ApiException.badRequest("Only answers can be rated");

        Feedback f = feedback.findByMessageIdAndUserId(m.getId(), me.id())
                .orElseGet(() -> new Feedback(m, users.getReferenceById(me.id())));
        f.update(req.rating() == Rating.UP ? 1 : -1, req.rating() == Rating.DOWN ? req.reason() : null,
                req.comment() == null || req.comment().isBlank() ? null : req.comment().strip());
        return FeedbackView.of(feedback.save(f));
    }

    @Transactional(readOnly = true)
    public FeedbackSummary summary() {
        long answers = messages.countByRole(Message.Role.ASSISTANT);
        long grounded = messages.countGrounded();
        long up = feedback.countByRating(1);
        long down = feedback.countByRating(-1);
        Map<Feedback.Reason, Long> reasons = new EnumMap<>(Feedback.Reason.class);
        feedback.countNegativeByReason().forEach(r -> reasons.put(r.getReason(), r.getTotal()));
        var recent = feedback.findRecentNegative(Limit.of(10)).stream()
                .map(f -> new NegativeExample(f.getMessage().getId(), excerpt(f.getMessage().getContent()),
                        f.getReason(), f.getComment(), f.getCreatedAt()))
                .toList();
        return new FeedbackSummary(answers, grounded, ratio(grounded, answers), up + down, up, down,
                ratio(up, up + down), reasons, recent);
    }

    private static double ratio(long a, long b) { return b == 0 ? 0 : (double) a / b; }

    private static String excerpt(String s) { return s.length() <= 200 ? s : s.substring(0, 200) + "…"; }
}
