package com.devsage.common;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiUnavailableExceptionTest {

    @Test
    void wrapsTransportFailures() {
        assertThatThrownBy(() -> AiUnavailableException.call(() -> {
            throw new ResourceAccessException("Connection refused: localhost:11434");
        })).isInstanceOf(AiUnavailableException.class).hasMessageContaining("11434");
    }

    @Test
    void letsApiExceptionsThrough() {
        assertThatThrownBy(() -> AiUnavailableException.call(() -> {
            throw ApiException.badRequest("nope");
        })).isInstanceOf(ApiException.class);
    }

    @Test
    void returnsValue() {
        assertThat(AiUnavailableException.call(() -> 42)).isEqualTo(42);
    }

    @Test
    void extractsOllamaErrorText() {
        var e = new AiUnavailableException(new RuntimeException(
                "HTTP 500 - {\"error\": \"model requires more system memory (5.6 GiB) than is available (3.1 GiB)\"}"));
        assertThat(e.reason()).isEqualTo("model requires more system memory (5.6 GiB) than is available (3.1 GiB)");
    }

    @Test
    void extractsOpenAiErrorMessage() {
        var e = new AiUnavailableException(new RuntimeException(
                "HTTP 429 - {\"error\": {\"message\": \"You exceeded your current quota\", \"type\": \"insufficient_quota\"}}"));
        assertThat(e.reason()).isEqualTo("You exceeded your current quota");
    }

    @Test
    void explainsConnectionRefused() {
        var e = new AiUnavailableException(new RuntimeException("I/O error", new java.net.ConnectException("Connection refused")));
        assertThat(e.reason()).contains("is Ollama running");
    }
}
