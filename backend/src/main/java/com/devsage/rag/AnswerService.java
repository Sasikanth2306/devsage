package com.devsage.rag;

import com.devsage.common.AiUnavailableException;
import com.devsage.knowledge.HybridRetriever;
import com.devsage.knowledge.RetrievedChunk;
import com.devsage.security.AccessScope;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Retrieval-augmented answering with hallucination control at two levels:
 * <ol>
 *   <li>Before the LLM: if retrieval finds no sufficiently relevant passage, DevSage refuses without calling the model.</li>
 *   <li>After the LLM: the model is told to emit a refusal token when the passages don't answer the question, and an
 *       answer without any valid citation is flagged as not grounded.</li>
 * </ol>
 */
@Service
public class AnswerService {

    public static final String FALLBACK = """
            I don't have enough information in the knowledge base to answer that reliably, so I won't guess.

            You could:
            - rephrase with the exact error message, status code or service name,
            - upload the relevant runbook or design doc, or
            - open an incident so the owning team can investigate.""";

    private final HybridRetriever retriever;
    private final ChatClient chatClient;

    public AnswerService(HybridRetriever retriever, ChatClient chatClient) {
        this.retriever = retriever;
        this.chatClient = chatClient;
    }

    public Answer answer(AccessScope scope, String question, List<Message> history) {
        long start = System.currentTimeMillis();
        HybridRetriever.Result retrieval = retriever.retrieve(retrievalQuery(question, history), scope);
        if (!retrieval.sufficient()) {
            return refusal(start);
        }
        List<RetrievedChunk> chunks = retrieval.chunks();

        ChatResponse response = AiUnavailableException.call(() -> chatClient.prompt()
                .system(PromptBuilder.system(chunks))
                .messages(history)
                .user(question)
                .call()
                .chatResponse());
        String raw = response == null || response.getResult() == null ? "" : response.getResult().getOutput().getText();
        String model = response == null || response.getMetadata() == null ? null : response.getMetadata().getModel();

        AnswerParser.Parsed parsed = AnswerParser.parse(raw, chunks.size());
        if (parsed.refused()) {
            return refusal(start);
        }
        List<Answer.SourceRef> refs = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            refs.add(new Answer.SourceRef(i + 1, chunks.get(i), parsed.cited().contains(i + 1)));
        }
        boolean grounded = !parsed.cited().isEmpty();
        return new Answer(parsed.text(), grounded, false, refs, parsed.followUps(), model,
                System.currentTimeMillis() - start);
    }

    /**
     * Short follow-ups ("what about staging?") carry little meaning on their own, so the previous question is
     * added to the retrieval query. The LLM still sees the real question plus the conversation history.
     */
    static String retrievalQuery(String question, List<Message> history) {
        if (question.split("\\s+").length >= 8) return question;
        for (int i = history.size() - 1; i >= 0; i--) {
            if (history.get(i) instanceof UserMessage um) {
                return um.getText() + " " + question;
            }
        }
        return question;
    }

    private static Answer refusal(long start) {
        return new Answer(FALLBACK, false, true, List.of(), List.of(), null, System.currentTimeMillis() - start);
    }
}
