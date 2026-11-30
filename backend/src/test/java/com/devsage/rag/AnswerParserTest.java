package com.devsage.rag;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AnswerParserTest {

    @Test
    void detectsRefusalToken() {
        assertThat(AnswerParser.parse("INSUFFICIENT_CONTEXT", 3).refused()).isTrue();
        assertThat(AnswerParser.parse("  insufficient_context.", 3).refused()).isTrue();
        assertThat(AnswerParser.parse("", 3).refused()).isTrue();
    }

    @Test
    void extractsValidCitationsAndDropsInventedOnes() {
        var p = AnswerParser.parse("Check readiness [1] and the pool [3]. Also [7].", 3);
        assertThat(p.refused()).isFalse();
        assertThat(p.cited()).containsExactly(1, 3);
        assertThat(p.text()).doesNotContain("[7]").contains("[1]", "[3]");
    }

    @Test
    void extractsAndStripsFollowUps() {
        var p = AnswerParser.parse("Roll back first [1].\n\nFOLLOW_UPS: How do I roll back? | What is maxSurge? | ", 2);
        assertThat(p.followUps()).containsExactly("How do I roll back?", "What is maxSurge?");
        assertThat(p.text()).isEqualTo("Roll back first [1].");
    }

    @Test
    void answerWithoutCitationsHasEmptyCitedSet() {
        assertThat(AnswerParser.parse("Probably DNS.", 2).cited()).isEmpty();
    }
}
