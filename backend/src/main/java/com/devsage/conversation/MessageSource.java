package com.devsage.conversation;

import com.devsage.knowledge.SourceType;
import jakarta.persistence.*;

/** A knowledge chunk that was given to the model for an answer, and whether the answer actually cited it. */
@Entity
@Table(name = "message_sources")
public class MessageSource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "message_id")
    private Message message;

    @Column(name = "citation_no", nullable = false)
    private int citationNo;

    @Column(name = "chunk_id", nullable = false)
    private long chunkId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false)
    private SourceType sourceType;

    @Column(name = "source_id", nullable = false)
    private long sourceId;

    @Column(nullable = false)
    private String title;

    @Column(name = "page_number")
    private Integer pageNumber;

    @Column(nullable = false, columnDefinition = "text")
    private String snippet;

    @Column(nullable = false)
    private double score;

    @Column(nullable = false)
    private boolean cited;

    protected MessageSource() {}

    public MessageSource(int citationNo, long chunkId, SourceType sourceType, long sourceId, String title,
                         Integer pageNumber, String snippet, double score, boolean cited) {
        this.citationNo = citationNo;
        this.chunkId = chunkId;
        this.sourceType = sourceType;
        this.sourceId = sourceId;
        this.title = title;
        this.pageNumber = pageNumber;
        this.snippet = snippet;
        this.score = score;
        this.cited = cited;
    }

    void setMessage(Message message) { this.message = message; }

    public Long getId() { return id; }
    public int getCitationNo() { return citationNo; }
    public long getChunkId() { return chunkId; }
    public SourceType getSourceType() { return sourceType; }
    public long getSourceId() { return sourceId; }
    public String getTitle() { return title; }
    public Integer getPageNumber() { return pageNumber; }
    public String getSnippet() { return snippet; }
    public double getScore() { return score; }
    public boolean isCited() { return cited; }
}
