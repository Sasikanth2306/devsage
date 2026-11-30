package com.devsage.evaluation;

import com.devsage.common.ApiException;
import com.devsage.rag.Answer;
import com.devsage.rag.AnswerService;
import com.devsage.security.AccessScope;
import com.devsage.security.AuthUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Runs the evaluation dataset through the real retrieval + answer pipeline and records retrieval relevance, answer
 * correctness (keyword coverage), citation accuracy and unsupported answers.
 */
@Service
public class EvaluationService {

    private static final Logger log = LoggerFactory.getLogger(EvaluationService.class);
    static final String DATASET = "eval/devsage-eval.json";

    private final AnswerService answers;
    private final EvalRunRepository runs;
    private final EvalResultRepository results;
    private final ThreadPoolTaskExecutor executor;
    private final List<EvalCase> dataset;

    public EvaluationService(AnswerService answers, EvalRunRepository runs, EvalResultRepository results,
                             ThreadPoolTaskExecutor evaluationExecutor, JsonMapper json) throws IOException {
        this.answers = answers;
        this.runs = runs;
        this.results = results;
        this.executor = evaluationExecutor;
        try (InputStream in = new ClassPathResource(DATASET).getInputStream()) {
            this.dataset = List.copyOf(json.readValue(in, new TypeReference<List<EvalCase>>() {}));
        }
    }

    public List<EvalCase> dataset() { return dataset; }

    /** Starts a run in the background and returns it immediately; poll GET /admin/evaluations/{id}. */
    public EvalRun start(AuthUser me) {
        if (runs.existsByStatus(EvalRun.Status.RUNNING)) throw ApiException.conflict("An evaluation is already running");
        EvalRun run = runs.save(new EvalRun(me.id()));
        executor.execute(() -> execute(run.getId()));
        return run;
    }

    void execute(Long runId) {
        EvalRun run = runs.findById(runId).orElseThrow();
        try {
            List<EvalMetrics.CaseScore> scores = new ArrayList<>();
            List<Long> latencies = new ArrayList<>();
            for (EvalCase c : dataset) {
                // Evaluation searches the whole knowledge base (admin scope) so results don't depend on who runs it.
                Answer a = answers.answer(AccessScope.system(), c.question(), List.of());
                List<String> titles = a.sources().stream().map(s -> s.chunk().title()).toList();
                EvalMetrics.CaseScore s = EvalMetrics.score(c, a, titles);
                scores.add(s);
                latencies.add(a.latencyMs());
                results.save(new EvalResult(runId, c, s, a.text(), String.join("\n", titles), a.latencyMs()));
            }
            List<EvalCase> cases = dataset;
            run.complete(cases.size(),
                    avg(indices(cases, true).stream().map(i -> scores.get(i).retrievalHit() ? 1.0 : 0.0)),
                    avg(indices(cases, true).stream().map(i -> scores.get(i).reciprocalRank())),
                    avg(scores.stream().map(EvalMetrics.CaseScore::citationPrecision).filter(Objects::nonNull)),
                    avg(scores.stream().map(EvalMetrics.CaseScore::keywordCoverage).filter(Objects::nonNull)),
                    avg(indices(cases, false).stream().map(i -> scores.get(i).refused() ? 1.0 : 0.0)),
                    avg(scores.stream().map(s -> s.unsupported() ? 1.0 : 0.0)),
                    avg(scores.stream().map(s -> s.passed() ? 1.0 : 0.0)),
                    latencies.stream().mapToLong(Long::longValue).average().orElse(0));
        } catch (Exception e) {
            log.error("Evaluation run {} failed", runId, e);
            run.fail(e.getMessage());
        }
        runs.save(run);
    }

    public List<EvalRun> list() { return runs.findAllByOrderByStartedAtDesc(); }

    public EvalRun get(Long id) { return runs.findById(id).orElseThrow(() -> ApiException.notFound("Evaluation run")); }

    public List<EvalResult> results(Long runId) { return results.findByRunIdOrderByIdAsc(runId); }

    private static List<Integer> indices(List<EvalCase> cases, boolean answerable) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < cases.size(); i++) if (cases.get(i).answerable() == answerable) out.add(i);
        return out;
    }

    private static Double avg(java.util.stream.Stream<Double> values) {
        List<Double> list = values.collect(Collectors.toList());
        return list.isEmpty() ? null : list.stream().mapToDouble(Double::doubleValue).average().orElse(0);
    }
}
