package com.devsage.rag;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses the model's raw output: refusal detection, citation extraction and follow-up questions. */
public final class AnswerParser {
    private AnswerParser() {}

    private static final Pattern CITATION = Pattern.compile("\\[(\\d{1,2})]");
    private static final Pattern FOLLOW_UPS = Pattern.compile("(?im)^\\s*\\**FOLLOW[_ -]?UPS\\**\\s*:\\s*(.*)$");

    public record Parsed(String text, boolean refused, Set<Integer> cited, List<String> followUps) {}

    public static Parsed parse(String raw, int sourceCount) {
        String text = raw == null ? "" : raw.strip();
        if (text.isEmpty() || text.toUpperCase(Locale.ROOT).startsWith(PromptBuilder.REFUSAL_TOKEN)
                || text.equalsIgnoreCase("\"" + PromptBuilder.REFUSAL_TOKEN + "\"")) {
            return new Parsed("", true, Set.of(), List.of());
        }

        List<String> followUps = new ArrayList<>();
        Matcher f = FOLLOW_UPS.matcher(text);
        if (f.find()) {
            for (String q : f.group(1).split("\\|")) {
                String s = q.strip().replaceAll("^[-*\\d.\\s]+", "");
                if (!s.isEmpty() && followUps.size() < 3) followUps.add(s);
            }
            text = (text.substring(0, f.start()) + text.substring(f.end())).strip();
        }

        // Drop citations to sources that do not exist; the model sometimes invents [7] with five sources.
        Set<Integer> cited = new TreeSet<>();
        StringBuilder cleaned = new StringBuilder();
        Matcher m = CITATION.matcher(text);
        while (m.find()) {
            int n = Integer.parseInt(m.group(1));
            if (n >= 1 && n <= sourceCount) {
                cited.add(n);
                m.appendReplacement(cleaned, Matcher.quoteReplacement(m.group()));
            } else {
                m.appendReplacement(cleaned, "");
            }
        }
        m.appendTail(cleaned);
        return new Parsed(cleaned.toString().strip(), false, cited, followUps);
    }
}
