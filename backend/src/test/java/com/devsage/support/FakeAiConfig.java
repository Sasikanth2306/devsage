package com.devsage.support;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Deterministic stand-ins for the LLM and embedding model, so integration tests exercise the real database,
 * retrieval and authorization paths without network calls.
 */
@TestConfiguration(proxyBeanMethods = false)
public class FakeAiConfig {

    public static final int DIMENSIONS = 768;

    /** Every system prompt the fake model received, for asserting what context reached the LLM. */
    public static final List<String> SYSTEM_PROMPTS = new CopyOnWriteArrayList<>();

    @Bean
    EmbeddingModel embeddingModel() {
        return new EmbeddingModel() {
            @Override
            public EmbeddingResponse call(EmbeddingRequest request) {
                List<Embedding> out = new ArrayList<>();
                for (int i = 0; i < request.getInstructions().size(); i++) {
                    out.add(new Embedding(hashEmbed(request.getInstructions().get(i)), i));
                }
                return new EmbeddingResponse(out);
            }

            @Override
            public float[] embed(Document document) {
                return hashEmbed(document.getText());
            }

            @Override
            public int dimensions() {
                return DIMENSIONS;
            }
        };
    }

    @Bean
    ChatModel chatModel() {
        return new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                String system = prompt.getSystemMessage() == null ? "" : prompt.getSystemMessage().getText();
                SYSTEM_PROMPTS.add(system);
                String reply;
                if (system.contains("on-call engineer")) {
                    reply = """
                            {"summary": "Matches a previous incident [1].",
                             "likelyCauses": [{"description": "Missing config", "citations": [1]}],
                             "steps": [{"title": "Roll back", "detail": "deployctl rollback", "citations": [1, 99]}],
                             "escalation": "Page payments on-call"}
                            """;
                } else if (system.contains("[1]")) {
                    reply = "According to the documentation, start with the readiness probe [1].\n"
                            + "FOLLOW_UPS: How do I roll back? | What does a 502 mean?";
                } else {
                    reply = "INSUFFICIENT_CONTEXT";
                }
                return new ChatResponse(List.of(new Generation(new AssistantMessage(reply))));
            }
        };
    }

    /** Bag-of-words hashing embedding: texts sharing words get high cosine similarity. */
    public static float[] hashEmbed(String text) {
        float[] v = new float[DIMENSIONS];
        for (String token : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (token.length() < 3) continue;
            v[Math.floorMod(token.hashCode(), DIMENSIONS)] += 1f;
        }
        double norm = 0;
        for (float f : v) norm += f * f;
        norm = Math.sqrt(norm);
        if (norm == 0) {
            v[0] = 1;
            return v;
        }
        for (int i = 0; i < v.length; i++) v[i] = (float) (v[i] / norm);
        return v;
    }
}
