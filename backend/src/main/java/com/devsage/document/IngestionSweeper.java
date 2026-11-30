package com.devsage.document;

import com.devsage.config.DevSageProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Safety net for the async pipeline: requeues jobs whose worker died and dispatches retries whose backoff elapsed.
 * Because document status lives in MySQL, nothing is lost if the app restarts mid-ingestion.
 */
@Component
public class IngestionSweeper {

    private static final Logger log = LoggerFactory.getLogger(IngestionSweeper.class);

    private final DocumentRepository documents;
    private final IngestionService ingestion;
    private final DevSageProperties.Ingestion cfg;

    public IngestionSweeper(DocumentRepository documents, IngestionService ingestion, DevSageProperties props) {
        this.documents = documents;
        this.ingestion = ingestion;
        this.cfg = props.ingestion();
    }

    @Scheduled(fixedDelayString = "${devsage.ingestion.sweep-interval:15s}", initialDelayString = "5s")
    @Transactional
    public void sweep() {
        Instant now = Instant.now();
        int requeued = documents.requeueStale(now.minus(cfg.staleAfter()), now);
        if (requeued > 0) log.warn("Requeued {} stale ingestion job(s)", requeued);
        for (Long id : documents.findDue(now, Limit.of(cfg.workers() * 4))) {
            try {
                ingestion.processAsync(id);
            } catch (TaskRejectedException e) {
                return; // pool is busy; the rest wait for the next sweep
            }
        }
    }
}
