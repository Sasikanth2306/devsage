package com.devsage.document;

import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.springframework.stereotype.Component;
import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Extracts text with Apache Tika, keeping page boundaries for PDFs (Tika emits one {@code <div class="page">} per
 * page), so citations can point at a page number.
 */
@Component
public class TextExtractor {

    public static final Set<String> SUPPORTED_TYPES = Set.of(
            "application/pdf", "text/plain", "text/markdown", "text/x-web-markdown");

    public record Page(Integer number, String text) {}

    public record Extracted(String mediaType, List<Page> pages) {
        public int pageCount() { return pages.size(); }
        public boolean isBlank() { return pages.stream().allMatch(p -> p.text().isBlank()); }
    }

    private final AutoDetectParser parser = new AutoDetectParser();

    public String detect(byte[] bytes, String filename) {
        Metadata md = new Metadata();
        md.set(TikaCoreProperties.RESOURCE_NAME_KEY, filename);
        try (TikaInputStream in = TikaInputStream.get(bytes)) {
            String type = parser.getDetector().detect(in, md, new ParseContext()).getBaseType().toString();
            // Tika reports .md as text/plain or x-web-markdown depending on content; normalize.
            if (filename != null && filename.toLowerCase().endsWith(".md")) return "text/markdown";
            return type;
        } catch (Exception e) {
            return "application/octet-stream";
        }
    }

    public Extracted extract(byte[] bytes, String filename) throws Exception {
        Metadata md = new Metadata();
        md.set(TikaCoreProperties.RESOURCE_NAME_KEY, filename);
        PageHandler handler = new PageHandler();
        try (TikaInputStream in = TikaInputStream.get(bytes)) {
            parser.parse(in, handler, md, new ParseContext());
        }
        String type = md.get(org.apache.tika.metadata.HttpHeaders.CONTENT_TYPE);
        return new Extracted(type, handler.pages());
    }

    /** SAX handler that splits text on Tika's page divs. Non-paged formats yield a single page with no number. */
    static final class PageHandler extends DefaultHandler {
        private final List<StringBuilder> pages = new ArrayList<>();
        private boolean paged;
        private StringBuilder current = new StringBuilder();

        @Override
        public void startElement(String uri, String localName, String qName, Attributes atts) {
            if ("div".equals(localName) && "page".equals(atts.getValue("class"))) {
                paged = true;
                current = new StringBuilder();
                pages.add(current);
            } else if (isBlock(localName)) {
                current.append('\n');
            }
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            if (isBlock(localName)) current.append('\n');
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            current.append(ch, start, length);
        }

        private static boolean isBlock(String name) {
            return switch (name) {
                case "p", "h1", "h2", "h3", "h4", "h5", "h6", "li", "pre", "tr", "br" -> true;
                default -> false;
            };
        }

        List<Page> pages() {
            if (!paged) return List.of(new Page(null, clean(current.toString())));
            List<Page> out = new ArrayList<>();
            for (int i = 0; i < pages.size(); i++) out.add(new Page(i + 1, clean(pages.get(i).toString())));
            return out;
        }

        private static String clean(String s) {
            return s.replace(' ', ' ').replaceAll("[ \\t]+", " ").replaceAll("\\n{3,}", "\n\n").trim();
        }
    }
}
