package com.devsage.evaluation;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "eval_runs")
public class EvalRun {

    public enum Status { RUNNING, COMPLETED, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "started_by", nullable = false)
    private Long startedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.RUNNING;

    @Column(name = "case_count") private int caseCount;
    @Column(name = "retrieval_hit_rate") private Double retrievalHitRate;
    private Double mrr;
    @Column(name = "citation_precision") private Double citationPrecision;
    @Column(name = "keyword_coverage") private Double keywordCoverage;
    @Column(name = "refusal_accuracy") private Double refusalAccuracy;
    @Column(name = "unsupported_rate") private Double unsupportedRate;
    @Column(name = "pass_rate") private Double passRate;
    @Column(name = "avg_latency_ms") private Double avgLatencyMs;
    @Column(name = "error_message") private String errorMessage;
    @Column(name = "started_at", nullable = false) private Instant startedAt = Instant.now();
    @Column(name = "finished_at") private Instant finishedAt;

    protected EvalRun() {}

    public EvalRun(Long startedBy) { this.startedBy = startedBy; }

    public void complete(int caseCount, Double hitRate, Double mrr, Double citationPrecision, Double keywordCoverage,
                         Double refusalAccuracy, Double unsupportedRate, Double passRate, Double avgLatencyMs) {
        this.status = Status.COMPLETED;
        this.caseCount = caseCount;
        this.retrievalHitRate = hitRate;
        this.mrr = mrr;
        this.citationPrecision = citationPrecision;
        this.keywordCoverage = keywordCoverage;
        this.refusalAccuracy = refusalAccuracy;
        this.unsupportedRate = unsupportedRate;
        this.passRate = passRate;
        this.avgLatencyMs = avgLatencyMs;
        this.finishedAt = Instant.now();
    }

    public void fail(String error) {
        this.status = Status.FAILED;
        this.errorMessage = error == null ? "Evaluation failed" : error.substring(0, Math.min(1000, error.length()));
        this.finishedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getStartedBy() { return startedBy; }
    public Status getStatus() { return status; }
    public int getCaseCount() { return caseCount; }
    public Double getRetrievalHitRate() { return retrievalHitRate; }
    public Double getMrr() { return mrr; }
    public Double getCitationPrecision() { return citationPrecision; }
    public Double getKeywordCoverage() { return keywordCoverage; }
    public Double getRefusalAccuracy() { return refusalAccuracy; }
    public Double getUnsupportedRate() { return unsupportedRate; }
    public Double getPassRate() { return passRate; }
    public Double getAvgLatencyMs() { return avgLatencyMs; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
}
