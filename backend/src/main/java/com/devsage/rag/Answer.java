package com.devsage.rag;

import com.devsage.knowledge.RetrievedChunk;

import java.util.List;

/**
 * The outcome of one grounded answer.
 *
 * @param grounded true when the model answered and cited at least one source
 * @param refused  true when DevSage declined because the evidence was insufficient
 */
public record Answer(String text, boolean grounded, boolean refused, List<SourceRef> sources,
                     List<String> followUps, String model, long latencyMs) {

    public record SourceRef(int citationNo, RetrievedChunk chunk, boolean cited) {}

    public List<SourceRef> citedSources() {
        return sources.stream().filter(SourceRef::cited).toList();
    }
}
