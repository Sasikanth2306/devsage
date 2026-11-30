package com.devsage.feedback;

import com.devsage.conversation.Message;
import com.devsage.user.User;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "feedback")
public class Feedback {

    public enum Reason { INCORRECT, INCOMPLETE, IRRELEVANT_SOURCES, NOT_HELPFUL, OTHER }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "message_id")
    private Message message;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    /** +1 helpful, -1 not helpful. */
    @Column(nullable = false)
    private int rating;

    @Enumerated(EnumType.STRING)
    private Reason reason;

    @Column(length = 2000)
    private String comment;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Feedback() {}

    public Feedback(Message message, User user) {
        this.message = message;
        this.user = user;
    }

    public void update(int rating, Reason reason, String comment) {
        this.rating = rating;
        this.reason = reason;
        this.comment = comment;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Message getMessage() { return message; }
    public User getUser() { return user; }
    public int getRating() { return rating; }
    public Reason getReason() { return reason; }
    public String getComment() { return comment; }
    public Instant getCreatedAt() { return createdAt; }
}
