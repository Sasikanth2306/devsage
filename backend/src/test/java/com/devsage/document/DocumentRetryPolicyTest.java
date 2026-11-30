package com.devsage.document;

import com.devsage.security.Visibility;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentRetryPolicyTest {

    Document doc() {
        return new Document(null, "t", "t.md", "text/markdown", 1, "x".repeat(64), "p", Visibility.PRIVATE, null);
    }

    @Test
    void failedAttemptsBackOffExponentiallyThenFail() {
        Document d = doc();
        Duration backoff = Duration.ofSeconds(10);

        d.markAttemptFailed("boom", 3, backoff);
        assertThat(d.getStatus()).isEqualTo(DocumentStatus.PENDING);
        assertThat(d.getNextAttemptAt()).isBetween(Instant.now().plusSeconds(8), Instant.now().plusSeconds(11));

        d.markAttemptFailed("boom", 3, backoff);
        assertThat(d.getNextAttemptAt()).isAfter(Instant.now().plusSeconds(18));

        d.markAttemptFailed("boom", 3, backoff);
        assertThat(d.getStatus()).isEqualTo(DocumentStatus.FAILED);
        assertThat(d.getAttempts()).isEqualTo(3);
        assertThat(d.getErrorMessage()).isEqualTo("boom");
    }

    @Test
    void manualRetryResetsAttempts() {
        Document d = doc();
        d.markAttemptFailed("boom", 1, Duration.ofSeconds(1));
        d.resetForRetry();
        assertThat(d.getStatus()).isEqualTo(DocumentStatus.PENDING);
        assertThat(d.getAttempts()).isZero();
    }
}
