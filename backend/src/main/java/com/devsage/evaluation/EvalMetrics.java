package com.devsage.evaluation;

import com.devsage.rag.Answer;

import java.util.List;
import java.util.Locale;

/** Pure scoring functions, kept separate so they are easy to unit test and explain. */
public final class EvalMetrics {
    private EvalMetrics() {}

    public record CaseScore(boolean retrievalHit, double reciprocalRank, Double citationPrecision,
                            Double keywordCoverage, boolean refused, boolean unsupported, boolean passed) {}

    public static CaseScore score(EvalCase c, Answer answer, List<String> retrievedTitles) {
        boolean refused = answer.refused();
        double rr = reciprocalRank(retrievedTitles, c.expectedSources());
        boolean hit = rr > 0;

        List<String> citedTitles = answer.citedSources().stream().map(s -> s.chunk().title()).toList();
        Double citationPrecision = citedTitles.isEmpty() ? null
                : (double) citedTitles.stream().filter(t -> matchesAny(t, c.expectedSources())).count() / citedTitles.size();

        Double coverage = c.answerable() && !refused ? keywordCoverage(answer.text(), c.expectedKeywords()) : null;

        // Unsupported = an answer the evidence does not back: answering the unanswerable, or answering without citing.
        boolean unsupported = c.answerable() ? (!refused && !answer.grounded()) : !refused;

        boolean passed = c.answerable()
                ? !refused && hit && answer.grounded() && (coverage == null || coverage >= 0.5)
                : refused;
        return new CaseScore(hit, rr, citationPrecision, coverage, refused, unsupported, passed);
    }

    /** 1/rank of the first retrieved title matching an expected source, or 0. */
    public static double reciprocalRank(List<String> retrievedTitles, List<String> expected) {
        if (expected == null || expected.isEmpty()) return 0;
        for (int i = 0; i < retrievedTitles.size(); i++) {
            if (matchesAny(retrievedTitles.get(i), expected)) return 1.0 / (i + 1);
        }
        return 0;
    }

    public static double keywordCoverage(String text, List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) return 1.0;
        String lower = text.toLowerCase(Locale.ROOT);
        long found = keywords.stream().filter(k -> lower.contains(k.toLowerCase(Locale.ROOT))).count();
        return (double) found / keywords.size();
    }

    static boolean matchesAny(String title, List<String> expected) {
        if (expected == null) return false;
        String t = title.toLowerCase(Locale.ROOT);
        return expected.stream().anyMatch(e -> t.contains(e.toLowerCase(Locale.ROOT)));
    }
}
