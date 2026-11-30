package com.devsage.rag;

import com.devsage.knowledge.RetrievedChunk;
import com.devsage.knowledge.SourceType;

import java.util.List;

/** Builds the grounded system prompt. Sources are numbered so the model can cite them as [n]. */
public final class PromptBuilder {
    private PromptBuilder() {}

    public static final String REFUSAL_TOKEN = "INSUFFICIENT_CONTEXT";

    static final String SYSTEM = """
            You are DevSage, a technical support assistant for software engineers. You answer using ONLY the numbered
            sources below, which come from the company's documentation, runbooks and incident history.

            Rules:
            1. Cite every factual statement with its source number, like [1] or [2][3]. Only cite numbers listed below.
            2. If the sources do not contain enough information to answer, reply with exactly %s and nothing else.
            3. Never fill gaps with outside knowledge. If the sources only partly answer, answer that part and say
               clearly what is missing.
            4. For troubleshooting, give ordered, concrete steps (commands, config keys, dashboards) taken from the sources.
            5. Be concise and use Markdown.
            6. Finish with one line: FOLLOW_UPS: <question> | <question> | <question>
               listing up to three follow-up questions these sources could answer.

            Sources:
            %s
            """;

    public static String system(List<RetrievedChunk> sources) {
        return SYSTEM.formatted(REFUSAL_TOKEN, formatSources(sources));
    }

    public static String formatSources(List<RetrievedChunk> sources) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sources.size(); i++) {
            RetrievedChunk c = sources.get(i);
            sb.append('[').append(i + 1).append("] ").append(c.title());
            if (c.pageNumber() != null) sb.append(", page ").append(c.pageNumber());
            sb.append(c.sourceType() == SourceType.INCIDENT ? " (past incident)" : " (document)").append('\n')
              .append(c.content().strip()).append("\n\n");
        }
        return sb.toString().strip();
    }
}
