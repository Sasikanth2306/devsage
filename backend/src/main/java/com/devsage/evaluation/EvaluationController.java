package com.devsage.evaluation;

import com.devsage.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/evaluations")
@Tag(name = "Evaluation", description = "Measure retrieval and answer quality against a labelled dataset")
public class EvaluationController {

    private final EvaluationService service;

    public EvaluationController(EvaluationService service) {
        this.service = service;
    }

    public record RunDetail(EvalRun run, List<EvalResult> results) {}

    @Operation(summary = "Start an evaluation run")
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public EvalRun start(@AuthenticationPrincipal AuthUser me) {
        return service.start(me);
    }

    @GetMapping
    public List<EvalRun> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public RunDetail get(@PathVariable Long id) {
        return new RunDetail(service.get(id), service.results(id));
    }

    @Operation(summary = "The evaluation dataset")
    @GetMapping("/dataset")
    public List<EvalCase> dataset() {
        return service.dataset();
    }
}
