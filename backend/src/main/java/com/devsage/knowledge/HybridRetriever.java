package com.devsage.knowledge;

import com.devsage.common.AiUnavailableException;
import com.devsage.config.DevSageProperties;
import com.devsage.security.AccessScope;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Hybrid retrieval: semantic (pgvector) and keyword (Postgres full-text) searches run under the same access filter,
 * then get merged with reciprocal rank fusion. A relevance gate decides whether the evidence is strong enough to answer.
 */
@Service
public class HybridRetriever {

    public static final Set<SourceType> ALL_SOURCES = EnumSet.allOf(SourceType.class);

    private final EmbeddingModel embeddingModel;
    private final KnowledgeStore store;
    private final DevSageProperties.Retrieval cfg;

    public HybridRetriever(EmbeddingModel embeddingModel, KnowledgeStore store, DevSageProperties props) {
        this.embeddingModel = embeddingModel;
        this.store = store;
        this.cfg = props.retrieval();
    }

    public record Result(List<RetrievedChunk> chunks, boolean sufficient, double bestSimilarity) {}

    public Result retrieve(String query, AccessScope scope) {
        return retrieve(query, scope, ALL_SOURCES, cfg.topK());
    }

    public Result retrieve(String query, AccessScope scope, Set<SourceType> types, int topK) {
        float[] q = AiUnavailableException.call(() -> embeddingModel.embed(query));
        List<RetrievedChunk> semantic = store.semanticSearch(q, scope, types, cfg.candidates());
        List<RetrievedChunk> keyword = store.keywordSearch(query, scope, types, cfg.candidates());

        List<RetrievedChunk> fused = RankFusion.fuse(semantic, keyword, cfg.rrfK(), cfg.candidates());
        fused = fillMissingSimilarity(fused, q);

        List<RetrievedChunk> relevant = fused.stream().filter(this::isRelevant).limit(topK).toList();
        double best = fused.stream().mapToDouble(RetrievedChunk::similarity).max().orElse(0);
        return new Result(relevant, !relevant.isEmpty(), best);
    }

    /** A passage counts as evidence if it is semantically close, or moderately close and also matches keywords. */
    boolean isRelevant(RetrievedChunk c) {
        return c.similarity() >= cfg.minSimilarity()
                || (c.keywordMatched() && c.similarity() >= cfg.keywordSupportedSimilarity());
    }

    private List<RetrievedChunk> fillMissingSimilarity(List<RetrievedChunk> fused, float[] q) {
        List<Long> missing = fused.stream().filter(c -> c.similarity() == 0).map(RetrievedChunk::chunkId).toList();
        if (missing.isEmpty()) return fused;
        Map<Long, Double> sims = store.similarities(q, missing);
        return fused.stream().map(c -> c.similarity() != 0 ? c : new RetrievedChunk(c.chunkId(), c.sourceType(),
                c.sourceId(), c.title(), c.pageNumber(), c.content(), sims.getOrDefault(c.chunkId(), 0.0),
                c.keywordScore(), c.fusedScore())).toList();
    }
}
