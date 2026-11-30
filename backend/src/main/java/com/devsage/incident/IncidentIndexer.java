package com.devsage.incident;

import com.devsage.document.Chunker;
import com.devsage.document.TextExtractor;
import com.devsage.knowledge.ChunkToStore;
import com.devsage.knowledge.KnowledgeStore;
import com.devsage.knowledge.SourceAccess;
import com.devsage.knowledge.SourceType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** Keeps each incident searchable in the knowledge base, so it becomes "incident history" for future questions. */
@Component
public class IncidentIndexer {

    private static final Logger log = LoggerFactory.getLogger(IncidentIndexer.class);

    private final Chunker chunker;
    private final EmbeddingModel embeddingModel;
    private final KnowledgeStore knowledge;

    public IncidentIndexer(Chunker chunker, EmbeddingModel embeddingModel, KnowledgeStore knowledge) {
        this.chunker = chunker;
        this.embeddingModel = embeddingModel;
        this.knowledge = knowledge;
    }

    /** Returns true if indexing succeeded. A failure never blocks saving the incident itself. */
    public boolean index(Incident incident) {
        try {
            String title = "Incident #" + incident.getId() + ": " + incident.getTitle();
            var chunks = chunker.chunk(List.of(new TextExtractor.Page(null, incident.toKnowledgeText())), title);
            List<float[]> vectors = embeddingModel.embed(chunks.stream().map(Chunker.Chunk::text).toList());
            List<ChunkToStore> rows = new ArrayList<>();
            for (int i = 0; i < chunks.size(); i++) {
                rows.add(new ChunkToStore(i, null, chunks.get(i).text(), vectors.get(i)));
            }
            knowledge.replace(SourceType.INCIDENT, incident.getId(), title,
                    new SourceAccess(incident.getCreatedBy().getId(), incident.getTeam(), incident.getVisibility()), rows);
            return true;
        } catch (Exception e) {
            log.warn("Could not index incident {}: {}", incident.getId(), e.toString());
            return false;
        }
    }
}
