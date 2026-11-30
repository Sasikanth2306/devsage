package com.devsage.document;

import com.devsage.config.DevSageProperties;
import com.devsage.knowledge.ChunkToStore;
import com.devsage.knowledge.KnowledgeStore;
import com.devsage.knowledge.SourceAccess;
import com.devsage.knowledge.SourceType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Asynchronous ingestion: extract text (Tika) → chunk → embed in batches → write to pgvector → mark READY.
 * Failures are retried with exponential backoff by {@link IngestionSweeper}, up to maxAttempts.
 */
@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final DocumentRepository documents;
    private final FileStorage storage;
    private final TextExtractor extractor;
    private final Chunker chunker;
    private final EmbeddingModel embeddingModel;
    private final KnowledgeStore knowledge;
    private final TransactionTemplate tx;
    private final DevSageProperties.Ingestion cfg;

    public IngestionService(DocumentRepository documents, FileStorage storage, TextExtractor extractor, Chunker chunker,
                            EmbeddingModel embeddingModel, KnowledgeStore knowledge,
                            PlatformTransactionManager transactionManager, DevSageProperties props) {
        this.documents = documents;
        this.storage = storage;
        this.extractor = extractor;
        this.chunker = chunker;
        this.embeddingModel = embeddingModel;
        this.knowledge = knowledge;
        this.tx = new TransactionTemplate(transactionManager);
        this.cfg = props.ingestion();
    }

    /** Fires only after the upload transaction commits, so the worker always sees the row. */
    @Async("ingestionExecutor")
    @TransactionalEventListener
    public void onUploaded(DocumentUploadedEvent event) {
        process(event.documentId());
    }

    @Async("ingestionExecutor")
    public void processAsync(Long documentId) {
        process(documentId);
    }

    /** Runs one ingestion attempt. Public and synchronous so tests can drive it directly. */
    public void process(Long documentId) {
        Integer claimed = tx.execute(s -> documents.claim(documentId, Instant.now()));
        if (claimed == null || claimed == 0) {
            return; // someone else has it, or it is no longer pending
        }
        try {
            Document doc = tx.execute(s -> {
                Document d = documents.findById(documentId).orElseThrow();
                d.getOwner().getId(); // initialize
                return d;
            });
            byte[] bytes = storage.read(doc.getStoragePath());
            TextExtractor.Extracted extracted = extractor.extract(bytes, doc.getFilename());
            if (extracted.isBlank()) {
                throw new IllegalStateException("No extractable text (is this a scanned PDF without OCR?)");
            }
            List<Chunker.Chunk> chunks = chunker.chunk(extracted.pages(), doc.getTitle());
            List<ChunkToStore> rows = embed(doc.getTitle(), chunks);
            knowledge.replace(SourceType.DOCUMENT, doc.getId(), doc.getTitle(),
                    new SourceAccess(doc.getOwner().getId(), doc.getTeam(), doc.getVisibility()), rows);
            tx.executeWithoutResult(s -> documents.findById(documentId)
                    .ifPresent(d -> d.markReady(extracted.pageCount(), rows.size())));
            log.info("Document {} ready: {} pages, {} chunks", documentId, extracted.pageCount(), rows.size());
        } catch (Exception e) {
            log.warn("Ingestion of document {} failed: {}", documentId, e.toString());
            tx.executeWithoutResult(s -> documents.findById(documentId)
                    .ifPresent(d -> d.markAttemptFailed(e.getMessage(), cfg.maxAttempts(), cfg.retryBackoff())));
        }
    }

    private List<ChunkToStore> embed(String title, List<Chunker.Chunk> chunks) {
        List<ChunkToStore> out = new ArrayList<>(chunks.size());
        for (int start = 0; start < chunks.size(); start += cfg.embeddingBatchSize()) {
            List<Chunker.Chunk> batch = chunks.subList(start, Math.min(chunks.size(), start + cfg.embeddingBatchSize()));
            // Prefixing the title gives short chunks the context of the document they came from.
            List<float[]> vectors = embeddingModel.embed(batch.stream().map(c -> title + "\n\n" + c.text()).toList());
            for (int i = 0; i < batch.size(); i++) {
                Chunker.Chunk c = batch.get(i);
                out.add(new ChunkToStore(c.index(), c.pageNumber(), c.text(), vectors.get(i)));
            }
        }
        return out;
    }
}
