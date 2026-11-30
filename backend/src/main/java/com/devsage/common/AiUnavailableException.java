package com.devsage.common;

import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The chat or embedding model could not be reached or refused the request (Ollama down, out of memory, bad key). */
public class AiUnavailableException extends RuntimeException {

    private static final Pattern PROVIDER_ERROR = Pattern.compile("\"error\"\\s*:\\s*(?:\\{[^}]*?\"message\"\\s*:\\s*)?\"((?:[^\"\\\\]|\\\\.)*)\"");

    private final String reason;

    public AiUnavailableException(Throwable cause) {
        super("AI provider call failed: " + cause.getMessage(), cause);
        this.reason = reasonFrom(cause);
    }

    /** A short, human-readable reason, e.g. Ollama's "model requires more system memory (5.6 GiB) than is available". */
    public String reason() { return reason; }

    /** Runs a model call, translating any provider/transport failure into {@link AiUnavailableException}. */
    public static <T> T call(Supplier<T> modelCall) {
        try {
            return modelCall.get();
        } catch (ApiException | AiUnavailableException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AiUnavailableException(e);
        }
    }

    static String reasonFrom(Throwable e) {
        // Prefer the provider's own error text (Ollama and OpenAI both return {"error": ...}).
        for (Throwable t = e; t != null; t = t.getCause()) {
            String msg = t.getMessage();
            if (msg == null) continue;
            Matcher m = PROVIDER_ERROR.matcher(msg);
            if (m.find()) return truncate(m.group(1).replace("\\\"", "\""));
        }
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        String msg = root.getMessage() != null ? root.getMessage() : root.getClass().getSimpleName();
        if (root instanceof java.net.ConnectException || msg.contains("Connection refused")) {
            return "could not connect to the model server (is Ollama running?)";
        }
        if (root instanceof java.net.SocketTimeoutException || root instanceof java.util.concurrent.TimeoutException
                || msg.toLowerCase().contains("timed out")) {
            return "the model took too long to answer";
        }
        return truncate(msg);
    }

    private static String truncate(String s) {
        return s.length() <= 300 ? s : s.substring(0, 300) + "…";
    }
}
