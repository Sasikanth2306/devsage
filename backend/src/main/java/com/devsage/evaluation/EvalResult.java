package com.devsage.evaluation;

import jakarta.persistence.*;

@Entity
@Table(name = "eval_results")
public class EvalResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false) private Long runId;
    @Column(name = "case_id", nullable = false) private String caseId;
    @Column(nullable = false, columnDefinition = "text") private String question;
    @Column(nullable = false) private boolean answerable;
    @Column(name = "retrieval_hit", nullable = false) private boolean retrievalHit;
    @Column(name = "reciprocal_rank", nullable = false) private double reciprocalRank;
    @Column(name = "citation_precision") private Double citationPrecision;
    @Column(name = "keyword_coverage") private Double keywordCoverage;
    @Column(nullable = false) private boolean refused;
    @Column(nullable = false) private boolean passed;
    @Column(columnDefinition = "mediumtext") private String answer;
    @Column(name = "retrieved_titles", columnDefinition = "text") private String retrievedTitles;
    @Column(name = "latency_ms", nullable = false) private long latencyMs;

    protected EvalResult() {}

    public EvalResult(Long runId, EvalCase c, EvalMetrics.CaseScore s, String answer, String retrievedTitles, long latencyMs) {
        this.runId = runId;
        this.caseId = c.id();
        this.question = c.question();
        this.answerable = c.answerable();
        this.retrievalHit = s.retrievalHit();
        this.reciprocalRank = s.reciprocalRank();
        this.citationPrecision = s.citationPrecision();
        this.keywordCoverage = s.keywordCoverage();
        this.refused = s.refused();
        this.passed = s.passed();
        this.answer = answer;
        this.retrievedTitles = retrievedTitles;
        this.latencyMs = latencyMs;
    }

    public Long getId() { return id; }
    public Long getRunId() { return runId; }
    public String getCaseId() { return caseId; }
    public String getQuestion() { return question; }
    public boolean isAnswerable() { return answerable; }
    public boolean isRetrievalHit() { return retrievalHit; }
    public double getReciprocalRank() { return reciprocalRank; }
    public Double getCitationPrecision() { return citationPrecision; }
    public Double getKeywordCoverage() { return keywordCoverage; }
    public boolean isRefused() { return refused; }
    public boolean isPassed() { return passed; }
    public String getAnswer() { return answer; }
    public String getRetrievedTitles() { return retrievedTitles; }
    public long getLatencyMs() { return latencyMs; }
}
