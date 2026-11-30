package com.devsage.knowledge;

/**
 * A chunk returned by hybrid retrieval.
 *
 * @param similarity   cosine similarity to the query embedding (0..1), or 0 if it only matched by keyword
 * @param keywordScore Postgres ts_rank_cd, or 0 if it only matched semantically
 * @param fusedScore   reciprocal-rank-fusion score used for ordering
 */
public record RetrievedChunk(
        long chunkId,
        SourceType sourceType,
        long sourceId,
        String title,
        Integer pageNumber,
        String content,
        double similarity,
        double keywordScore,
        double fusedScore) {

    public boolean keywordMatched() { return keywordScore > 0; }

    public RetrievedChunk withFusedScore(double score) {
        return new RetrievedChunk(chunkId, sourceType, sourceId, title, pageNumber, content, similarity, keywordScore, score);
    }

    public RetrievedChunk mergeKeyword(double kw) {
        return new RetrievedChunk(chunkId, sourceType, sourceId, title, pageNumber, content, similarity, kw, fusedScore);
    }
}
