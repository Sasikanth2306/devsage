package com.devsage.knowledge;

import com.devsage.security.AccessScope;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

/** Reads and writes the pgvector knowledge base. */
@Repository
public class KnowledgeStore {

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;

    public KnowledgeStore(@Qualifier("vectorJdbcClient") JdbcClient jdbc,
                          @Qualifier("vectorTransactionManager") PlatformTransactionManager txManager) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(txManager);
    }

    /** Atomically replaces every chunk of a source, so re-processing never leaves a half-indexed document. */
    public void replace(SourceType type, long sourceId, String title, SourceAccess access, List<ChunkToStore> chunks) {
        tx.executeWithoutResult(status -> {
            deleteSource(type, sourceId);
            for (ChunkToStore c : chunks) {
                jdbc.sql("""
                        INSERT INTO document_chunks
                            (source_type, source_id, chunk_index, title, page_number, content, embedding, owner_id, team, visibility)
                        VALUES (:type, :sourceId, :idx, :title, :page, :content, CAST(:embedding AS vector), :owner, :team, :visibility)
                        """)
                        .param("type", type.name())
                        .param("sourceId", sourceId)
                        .param("idx", c.chunkIndex())
                        .param("title", title)
                        .param("page", c.pageNumber())
                        .param("content", c.content())
                        .param("embedding", toVectorLiteral(c.embedding()))
                        .param("owner", access.ownerId())
                        .param("team", access.team())
                        .param("visibility", access.visibility().name())
                        .update();
            }
        });
    }

    public void deleteSource(SourceType type, long sourceId) {
        jdbc.sql("DELETE FROM document_chunks WHERE source_type = :type AND source_id = :id")
                .param("type", type.name()).param("id", sourceId).update();
    }

    public void updateAccess(SourceType type, long sourceId, String title, SourceAccess access) {
        jdbc.sql("""
                UPDATE document_chunks SET team = :team, visibility = :visibility, owner_id = :owner, title = :title
                WHERE source_type = :type AND source_id = :id
                """)
                .param("team", access.team()).param("visibility", access.visibility().name())
                .param("owner", access.ownerId()).param("title", title)
                .param("type", type.name()).param("id", sourceId)
                .update();
    }

    /** Nearest neighbours by cosine distance (HNSW index), restricted to what the caller can read. */
    public List<RetrievedChunk> semanticSearch(float[] queryEmbedding, AccessScope scope, Set<SourceType> types, int limit) {
        AccessFilter.Sql access = AccessFilter.forScope(scope);
        return jdbc.sql("""
                SELECT c.id, c.source_type, c.source_id, c.title, c.page_number, c.content,
                       1 - (c.embedding <=> CAST(:q AS vector)) AS similarity, 0.0 AS keyword_score
                FROM document_chunks c
                WHERE c.source_type IN (:types) AND %s
                ORDER BY c.embedding <=> CAST(:q AS vector)
                LIMIT :limit
                """.formatted(access.predicate()))
                .param("q", toVectorLiteral(queryEmbedding))
                .param("types", typeNames(types))
                .params(access.params())
                .param("limit", limit)
                .query(KnowledgeStore::mapRow)
                .list();
    }

    /**
     * Full-text search. Query terms are OR-ed (plainto_tsquery ANDs them), because a support question rarely repeats
     * every word of the runbook; ranking still favours passages matching more terms. This catches exact technical
     * tokens such as error codes, exception names and endpoints that embeddings blur.
     */
    public List<RetrievedChunk> keywordSearch(String query, AccessScope scope, Set<SourceType> types, int limit) {
        AccessFilter.Sql access = AccessFilter.forScope(scope);
        return jdbc.sql("""
                WITH q AS (
                    SELECT NULLIF(replace(plainto_tsquery('english', :query)::text, ' & ', ' | '), '') AS text
                )
                SELECT c.id, c.source_type, c.source_id, c.title, c.page_number, c.content,
                       0.0 AS similarity, ts_rank_cd(c.content_tsv, to_tsquery('english', q.text)) AS keyword_score
                FROM document_chunks c, q
                WHERE q.text IS NOT NULL
                  AND c.content_tsv @@ to_tsquery('english', q.text)
                  AND c.source_type IN (:types) AND %s
                ORDER BY keyword_score DESC
                LIMIT :limit
                """.formatted(access.predicate()))
                .param("query", query)
                .param("types", typeNames(types))
                .params(access.params())
                .param("limit", limit)
                .query(KnowledgeStore::mapRow)
                .list();
    }

    /** Cosine similarity for specific chunks, used to fill in similarity for keyword-only hits. */
    public Map<Long, Double> similarities(float[] queryEmbedding, Collection<Long> chunkIds) {
        if (chunkIds.isEmpty()) return Map.of();
        Map<Long, Double> out = new HashMap<>();
        jdbc.sql("SELECT id, 1 - (embedding <=> CAST(:q AS vector)) AS s FROM document_chunks WHERE id IN (:ids)")
                .param("q", toVectorLiteral(queryEmbedding))
                .param("ids", chunkIds)
                .query((rs, n) -> out.put(rs.getLong("id"), rs.getDouble("s")))
                .list();
        return out;
    }

    public long countChunks() {
        return jdbc.sql("SELECT count(*) FROM document_chunks").query(Long.class).single();
    }

    static String toVectorLiteral(float[] v) {
        StringBuilder sb = new StringBuilder(v.length * 10).append('[');
        for (int i = 0; i < v.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(v[i]);
        }
        return sb.append(']').toString();
    }

    private static List<String> typeNames(Set<SourceType> types) {
        return types.stream().map(Enum::name).toList();
    }

    private static RetrievedChunk mapRow(ResultSet rs, int rowNum) throws SQLException {
        int page = rs.getInt("page_number");
        return new RetrievedChunk(
                rs.getLong("id"),
                SourceType.valueOf(rs.getString("source_type")),
                rs.getLong("source_id"),
                rs.getString("title"),
                rs.wasNull() ? null : page,
                rs.getString("content"),
                rs.getDouble("similarity"),
                rs.getDouble("keyword_score"),
                0.0);
    }
}
