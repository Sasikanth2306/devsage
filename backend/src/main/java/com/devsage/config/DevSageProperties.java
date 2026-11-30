package com.devsage.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "devsage")
public record DevSageProperties(
        Jwt jwt,
        Cors cors,
        Storage storage,
        Ingestion ingestion,
        Retrieval retrieval,
        Bootstrap bootstrap) {

    public record Jwt(String secret, Duration ttl) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Storage(String path) {}

    /**
     * Async ingestion: worker count, attempts before FAILED, how long a PROCESSING job may run before the sweeper
     * assumes the worker died, and chunking/embedding settings.
     */
    public record Ingestion(int workers, int maxAttempts, Duration staleAfter, Duration retryBackoff,
                            int chunkSize, int chunkOverlap, int embeddingBatchSize, long maxFileBytes) {}

    /**
     * Hybrid retrieval tuning. minSimilarity is the vector-similarity bar below which DevSage refuses to answer
     * unless a keyword match supports the passage (keywordSupportedSimilarity).
     */
    public record Retrieval(int topK, int candidates, double minSimilarity, double keywordSupportedSimilarity,
                            int rrfK, int historyMessages) {}

    public record Bootstrap(String adminUsername, String adminEmail, String adminPassword, boolean seedSampleData) {}
}
