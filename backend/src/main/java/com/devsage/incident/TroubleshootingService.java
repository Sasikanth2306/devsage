package com.devsage.incident;

import com.devsage.common.AiUnavailableException;
import com.devsage.incident.IncidentDtos.*;
import com.devsage.knowledge.HybridRetriever;
import com.devsage.knowledge.RetrievedChunk;
import com.devsage.knowledge.SourceType;
import com.devsage.rag.PromptBuilder;
import com.devsage.security.AuthUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Incident troubleshooting: for an error message, retrieve similar past incidents and relevant runbooks separately
 * (so neither crowds out the other), then ask the model for a structured, cited plan.
 */
@Service
public class TroubleshootingService {

    private static final Logger log = LoggerFactory.getLogger(TroubleshootingService.class);

    static final String NO_EVIDENCE = "No similar incidents or relevant runbooks were found for this error, so "
            + "DevSage can't suggest a grounded plan. Open an incident so the owning team can investigate; once it "
            + "is resolved it will help the next engineer who hits this.";

    private static final String SYSTEM = """
            You are DevSage, helping an on-call engineer troubleshoot a production issue.
            Use ONLY the numbered sources: past incidents (what happened before and how it was fixed) and runbooks.
            Cite sources by number in the "citations" arrays. Do not invent commands, services or settings.
            If the sources are only loosely related, say so in the summary and keep the plan short.

            %s

            Sources:
            %s
            """;

    private final HybridRetriever retriever;
    private final ChatClient chatClient;
    private final IncidentRepository incidents;

    public TroubleshootingService(HybridRetriever retriever, ChatClient chatClient, IncidentRepository incidents) {
        this.retriever = retriever;
        this.chatClient = chatClient;
        this.incidents = incidents;
    }

    public TroubleshootResponse troubleshoot(AuthUser me, TroubleshootRequest req) {
        long start = System.currentTimeMillis();
        String query = String.join(" ", Objects.toString(req.service(), ""), req.errorMessage(),
                Objects.toString(req.recentChanges(), "")).strip();

        var pastIncidents = retriever.retrieve(query, me.scope(), EnumSet.of(SourceType.INCIDENT), 3);
        var runbooks = retriever.retrieve(query, me.scope(), EnumSet.of(SourceType.DOCUMENT), 5);
        List<RetrievedChunk> sources = new ArrayList<>(pastIncidents.chunks());
        sources.addAll(runbooks.chunks());

        List<SimilarIncident> similar = similarIncidents(pastIncidents.chunks());
        if (sources.isEmpty()) {
            return new TroubleshootResponse(false, NO_EVIDENCE, List.of(), List.of(), null, List.of(), similar,
                    System.currentTimeMillis() - start);
        }

        var converter = new BeanOutputConverter<>(PlanDraft.class);
        String raw = AiUnavailableException.call(() -> chatClient.prompt()
                .system(SYSTEM.formatted(converter.getFormat(), PromptBuilder.formatSources(sources)))
                .user(describe(req))
                .call()
                .content());

        PlanDraft plan = parse(converter, raw);
        int n = sources.size();
        List<Cause> causes = Optional.ofNullable(plan.likelyCauses()).orElse(List.of()).stream()
                .map(c -> new Cause(c.description(), validCitations(c.citations(), n))).toList();
        List<Step> steps = Optional.ofNullable(plan.steps()).orElse(List.of()).stream()
                .map(s -> new Step(s.title(), s.detail(), validCitations(s.citations(), n))).toList();
        boolean grounded = causes.stream().anyMatch(c -> !c.citations().isEmpty())
                || steps.stream().anyMatch(s -> !s.citations().isEmpty());

        List<PlanSource> planSources = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            RetrievedChunk c = sources.get(i);
            planSources.add(new PlanSource(i + 1, c.sourceType(), c.sourceId(), c.title(), c.pageNumber(),
                    c.content().length() > 600 ? c.content().substring(0, 600) + "…" : c.content(), c.similarity()));
        }
        return new TroubleshootResponse(grounded, plan.summary(), causes, steps, plan.escalation(), planSources,
                similar, System.currentTimeMillis() - start);
    }

    static PlanDraft parse(BeanOutputConverter<PlanDraft> converter, String raw) {
        try {
            PlanDraft p = converter.convert(raw);
            if (p != null) return p;
        } catch (RuntimeException e) {
            log.debug("Plan was not valid JSON, falling back to text: {}", e.getMessage());
        }
        return new PlanDraft(raw == null ? "" : raw.strip(), List.of(), List.of(), null);
    }

    static List<Integer> validCitations(List<Integer> citations, int max) {
        if (citations == null) return List.of();
        return citations.stream().filter(Objects::nonNull).filter(c -> c >= 1 && c <= max).distinct().sorted().toList();
    }

    private static String describe(TroubleshootRequest req) {
        StringBuilder sb = new StringBuilder("Error: ").append(req.errorMessage().strip());
        if (req.service() != null && !req.service().isBlank()) sb.append("\nService: ").append(req.service());
        if (req.environment() != null && !req.environment().isBlank()) sb.append("\nEnvironment: ").append(req.environment());
        if (req.recentChanges() != null && !req.recentChanges().isBlank()) sb.append("\nRecent changes: ").append(req.recentChanges());
        return sb.append("\nWhat should I check first, and in what order?").toString();
    }

    List<SimilarIncident> similarIncidents(List<RetrievedChunk> chunks) {
        Map<Long, Double> best = new LinkedHashMap<>();
        for (RetrievedChunk c : chunks) best.merge(c.sourceId(), c.similarity(), Math::max);
        Map<Long, Incident> byId = new HashMap<>();
        incidents.findAllById(best.keySet()).forEach(i -> byId.put(i.getId(), i));
        return best.entrySet().stream()
                .filter(e -> byId.containsKey(e.getKey()))
                .map(e -> {
                    Incident i = byId.get(e.getKey());
                    return new SimilarIncident(i.getId(), i.getTitle(), i.getService(), i.getSeverity(), i.getStatus(),
                            i.getResolution(), e.getValue());
                }).toList();
    }
}
