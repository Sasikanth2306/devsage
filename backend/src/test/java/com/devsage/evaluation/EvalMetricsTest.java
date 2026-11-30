package com.devsage.evaluation;

import com.devsage.knowledge.RetrievedChunk;
import com.devsage.knowledge.SourceType;
import com.devsage.rag.Answer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EvalMetricsTest {

    static Answer.SourceRef ref(int n, String title, boolean cited) {
        return new Answer.SourceRef(n, new RetrievedChunk(n, SourceType.DOCUMENT, n, title, null, "x", 0.8, 0, 0), cited);
    }

    final EvalCase answerable = new EvalCase("c1", "q", true, List.of("Runbook"), List.of("readiness", "rollback"));
    final EvalCase unanswerable = new EvalCase("c2", "q", false, List.of(), List.of());

    @Test
    void reciprocalRankUsesFirstRelevantPosition() {
        assertThat(EvalMetrics.reciprocalRank(List.of("Other", "Payment Runbook"), List.of("runbook"))).isEqualTo(0.5);
        assertThat(EvalMetrics.reciprocalRank(List.of("Other"), List.of("runbook"))).isZero();
    }

    @Test
    void goodAnswerPasses() {
        Answer a = new Answer("Check readiness [1], then rollback.", true, false,
                List.of(ref(1, "Payment Runbook", true), ref(2, "Guide", false)), List.of(), "m", 10);
        var s = EvalMetrics.score(answerable, a, List.of("Payment Runbook", "Guide"));
        assertThat(s.passed()).isTrue();
        assertThat(s.citationPrecision()).isEqualTo(1.0);
        assertThat(s.keywordCoverage()).isEqualTo(1.0);
        assertThat(s.unsupported()).isFalse();
    }

    @Test
    void citingTheWrongSourceLowersCitationPrecision() {
        Answer a = new Answer("readiness rollback [1][2]", true, false,
                List.of(ref(1, "Payment Runbook", true), ref(2, "Unrelated", true)), List.of(), "m", 10);
        assertThat(EvalMetrics.score(answerable, a, List.of("Payment Runbook", "Unrelated")).citationPrecision())
                .isEqualTo(0.5);
    }

    @Test
    void answeringAnUnanswerableQuestionIsUnsupportedAndFails() {
        Answer a = new Answer("Use kafka-consumer-groups --reset-offsets", false, false, List.of(), List.of(), "m", 5);
        var s = EvalMetrics.score(unanswerable, a, List.of());
        assertThat(s.passed()).isFalse();
        assertThat(s.unsupported()).isTrue();
    }

    @Test
    void refusingAnUnanswerableQuestionPasses() {
        Answer a = new Answer("fallback", false, true, List.of(), List.of(), null, 1);
        assertThat(EvalMetrics.score(unanswerable, a, List.of()).passed()).isTrue();
    }
}
