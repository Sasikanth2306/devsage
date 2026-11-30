package com.devsage.knowledge;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RankFusionTest {

    static RetrievedChunk chunk(long id, double sim, double kw) {
        return new RetrievedChunk(id, SourceType.DOCUMENT, 1, "t" + id, null, "c", sim, kw, 0);
    }

    @Test
    void chunkFoundByBothSearchesRanksFirst() {
        var semantic = List.of(chunk(1, 0.9, 0), chunk(2, 0.8, 0));
        var keyword = List.of(chunk(3, 0, 0.5), chunk(2, 0, 0.4));

        var fused = RankFusion.fuse(semantic, keyword, 60, 10);

        assertThat(fused).extracting(RetrievedChunk::chunkId).containsExactly(2L, 1L, 3L);
        RetrievedChunk both = fused.getFirst();
        assertThat(both.similarity()).isEqualTo(0.8);
        assertThat(both.keywordScore()).isEqualTo(0.4);
        assertThat(both.fusedScore()).isEqualTo(1.0 / 62 + 1.0 / 62);
    }

    @Test
    void respectsLimit() {
        var semantic = List.of(chunk(1, 0.9, 0), chunk(2, 0.8, 0), chunk(3, 0.7, 0));
        assertThat(RankFusion.fuse(semantic, List.of(), 60, 2)).hasSize(2);
    }

    @Test
    void keywordOnlyHitIsKept() {
        var fused = RankFusion.fuse(List.of(), List.of(chunk(9, 0, 0.3)), 60, 5);
        assertThat(fused).singleElement().satisfies(c -> assertThat(c.keywordMatched()).isTrue());
    }
}
