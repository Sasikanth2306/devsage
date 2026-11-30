package com.devsage.rag;

import com.devsage.knowledge.HybridRetriever;
import com.devsage.knowledge.RetrievedChunk;
import com.devsage.knowledge.SourceType;
import com.devsage.security.AccessScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AnswerServiceTest {

    HybridRetriever retriever = mock(HybridRetriever.class);
    ChatClient chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
    AnswerService service = new AnswerService(retriever, chatClient);
    AccessScope scope = new AccessScope(1L, "payments", false);

    RetrievedChunk runbook = new RetrievedChunk(10, SourceType.DOCUMENT, 3, "Payment Service Runbook", 2,
            "Readiness probe failing...", 0.82, 0.3, 0.03);

    @BeforeEach
    void noHistoryRetrieval() {
        when(retriever.retrieve(anyString(), eq(scope)))
                .thenReturn(new HybridRetriever.Result(List.of(runbook), true, 0.82));
    }

    private void modelReplies(String text) {
        ChatResponse response = new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
        when(chatClient.prompt().system(anyString()).messages(anyList()).user(anyString()).call().chatResponse())
                .thenReturn(response);
    }

    @Test
    void refusesWithoutCallingTheModelWhenRetrievalIsInsufficient() {
        when(retriever.retrieve(anyString(), eq(scope))).thenReturn(new HybridRetriever.Result(List.of(), false, 0.2));

        Answer a = service.answer(scope, "How do I reset Kafka offsets?", List.of());

        assertThat(a.refused()).isTrue();
        assertThat(a.grounded()).isFalse();
        assertThat(a.text()).isEqualTo(AnswerService.FALLBACK);
        verify(chatClient, never()).prompt();
    }

    @Test
    void refusesWhenTheModelSaysContextIsInsufficient() {
        modelReplies("INSUFFICIENT_CONTEXT");
        Answer a = service.answer(scope, "What is the weekend on-call rate?", List.of());
        assertThat(a.refused()).isTrue();
        assertThat(a.sources()).isEmpty();
    }

    @Test
    void citedAnswerIsGroundedAndMarksCitedSources() {
        modelReplies("Check the readiness probe first [1].\nFOLLOW_UPS: How do I roll back?");
        Answer a = service.answer(scope, "payment-service returns 503 after deploy, what should I check first?", List.of());

        assertThat(a.grounded()).isTrue();
        assertThat(a.citedSources()).singleElement().satisfies(s -> assertThat(s.chunk().title()).contains("Runbook"));
        assertThat(a.followUps()).containsExactly("How do I roll back?");
    }

    @Test
    void uncitedAnswerIsNotGrounded() {
        modelReplies("It is probably the network.");
        Answer a = service.answer(scope, "payment-service returns 503 after deploy, what should I check first?", List.of());
        assertThat(a.refused()).isFalse();
        assertThat(a.grounded()).isFalse();
    }

    @Test
    void shortFollowUpQuestionsBorrowThePreviousQuestionForRetrieval() {
        var history = List.<org.springframework.ai.chat.messages.Message>of(
                new UserMessage("payment-service 503 after deployment"), new AssistantMessage("Check readiness [1]"));
        assertThat(AnswerService.retrievalQuery("and in staging?", history))
                .isEqualTo("payment-service 503 after deployment and in staging?");
        assertThat(AnswerService.retrievalQuery("What are the required properties for payment-service startup checks?", history))
                .startsWith("What are");
    }
}
