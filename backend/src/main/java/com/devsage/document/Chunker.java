package com.devsage.document;

import com.devsage.config.DevSageProperties;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Splits each page into token-bounded chunks with overlap, keeping the page number on every chunk. */
@Component
public class Chunker {

    public record Chunk(int index, Integer pageNumber, String text) {}

    private final TokenTextSplitter splitter;

    public Chunker(DevSageProperties props) {
        this.splitter = TokenTextSplitter.builder()
                .withChunkSize(props.ingestion().chunkSize())
                .withChunkOverlap(props.ingestion().chunkOverlap())
                .withMinChunkSizeChars(200)
                .withMinChunkLengthToEmbed(20)
                .withKeepSeparator(true)
                .build();
    }

    public List<Chunk> chunk(List<TextExtractor.Page> pages, String title) {
        List<Chunk> out = new ArrayList<>();
        for (TextExtractor.Page page : pages) {
            if (page.text().isBlank()) continue;
            var docs = splitter.apply(List.of(new org.springframework.ai.document.Document(page.text(), Map.of())));
            for (var d : docs) {
                String text = d.getText();
                if (text != null && !text.isBlank()) out.add(new Chunk(out.size(), page.number(), text.trim()));
            }
        }
        return out;
    }
}
