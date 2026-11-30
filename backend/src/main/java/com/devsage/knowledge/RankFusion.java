package com.devsage.knowledge;

import java.util.*;

/**
 * Reciprocal Rank Fusion: score(d) = sum over result lists of 1 / (k + rank(d)). It needs no score normalization,
 * which matters because cosine similarity and ts_rank_cd live on unrelated scales.
 */
public final class RankFusion {
    private RankFusion() {}

    public static List<RetrievedChunk> fuse(List<RetrievedChunk> semantic, List<RetrievedChunk> keyword, int k, int limit) {
        Map<Long, RetrievedChunk> byId = new LinkedHashMap<>();
        Map<Long, Double> scores = new HashMap<>();

        for (int i = 0; i < semantic.size(); i++) {
            RetrievedChunk c = semantic.get(i);
            byId.put(c.chunkId(), c);
            scores.merge(c.chunkId(), 1.0 / (k + i + 1), Double::sum);
        }
        for (int i = 0; i < keyword.size(); i++) {
            RetrievedChunk c = keyword.get(i);
            byId.merge(c.chunkId(), c, (existing, kw) -> existing.mergeKeyword(kw.keywordScore()));
            scores.merge(c.chunkId(), 1.0 / (k + i + 1), Double::sum);
        }

        return byId.values().stream()
                .map(c -> c.withFusedScore(scores.get(c.chunkId())))
                .sorted(Comparator.comparingDouble(RetrievedChunk::fusedScore).reversed()
                        .thenComparing(Comparator.comparingDouble(RetrievedChunk::similarity).reversed()))
                .limit(limit)
                .toList();
    }
}
