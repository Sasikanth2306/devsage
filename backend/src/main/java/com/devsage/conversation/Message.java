package com.devsage.conversation;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "messages")
public class Message {

    public enum Role { USER, ASSISTANT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id")
    private Conversation conversation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false, columnDefinition = "mediumtext")
    private String content;

    private Boolean grounded;

    @Column(name = "follow_ups", columnDefinition = "text")
    private String followUps;

    private String model;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "message", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("citationNo")
    private List<MessageSource> sources = new ArrayList<>();

    protected Message() {}

    public static Message user(Conversation c, String content) {
        Message m = new Message();
        m.conversation = c;
        m.role = Role.USER;
        m.content = content;
        return m;
    }

    public static Message assistant(Conversation c, String content, boolean grounded, List<String> followUps,
                                    String model, long latencyMs) {
        Message m = new Message();
        m.conversation = c;
        m.role = Role.ASSISTANT;
        m.content = content;
        m.grounded = grounded;
        m.followUps = followUps.isEmpty() ? null : String.join("\n", followUps);
        m.model = model;
        m.latencyMs = latencyMs;
        return m;
    }

    public void addSource(MessageSource s) {
        s.setMessage(this);
        sources.add(s);
    }

    public Long getId() { return id; }
    public Conversation getConversation() { return conversation; }
    public Role getRole() { return role; }
    public String getContent() { return content; }
    public Boolean getGrounded() { return grounded; }
    public List<String> getFollowUps() { return followUps == null ? List.of() : List.of(followUps.split("\n")); }
    public String getModel() { return model; }
    public Long getLatencyMs() { return latencyMs; }
    public Instant getCreatedAt() { return createdAt; }
    public List<MessageSource> getSources() { return sources; }
}
