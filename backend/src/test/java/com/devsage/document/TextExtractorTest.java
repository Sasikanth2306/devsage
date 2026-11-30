package com.devsage.document;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class TextExtractorTest {

    final TextExtractor extractor = new TextExtractor();

    @Test
    void markdownIsOnePageWithoutNumber() throws Exception {
        byte[] md = "# Runbook\n\nCheck the readiness probe.".getBytes(StandardCharsets.UTF_8);
        assertThat(extractor.detect(md, "runbook.md")).isEqualTo("text/markdown");
        var result = extractor.extract(md, "runbook.md");
        assertThat(result.pages()).singleElement().satisfies(p -> {
            assertThat(p.number()).isNull();
            assertThat(p.text()).contains("readiness probe");
        });
    }

    @Test
    void pdfKeepsPageNumbers() throws Exception {
        byte[] pdf = pdf("First page about deployments", "Second page about HikariCP");
        assertThat(extractor.detect(pdf, "guide.pdf")).isEqualTo("application/pdf");
        var result = extractor.extract(pdf, "guide.pdf");
        assertThat(result.pageCount()).isEqualTo(2);
        assertThat(result.pages().get(1).number()).isEqualTo(2);
        assertThat(result.pages().get(1).text()).contains("HikariCP");
    }

    static byte[] pdf(String... pages) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (String text : pages) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    cs.newLineAtOffset(72, 700);
                    cs.showText(text);
                    cs.endText();
                }
            }
            doc.save(out);
            return out.toByteArray();
        }
    }
}
