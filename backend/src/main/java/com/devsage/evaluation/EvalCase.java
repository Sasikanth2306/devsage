package com.devsage.evaluation;

import java.util.List;

/**
 * One evaluation question.
 *
 * @param expectedSources substrings of the titles that should be retrieved and cited
 * @param expectedKeywords facts a correct answer should mention
 * @param answerable false for questions the knowledge base cannot answer; the correct behaviour is to refuse
 */
public record EvalCase(String id, String question, boolean answerable, List<String> expectedSources,
                       List<String> expectedKeywords) {}
