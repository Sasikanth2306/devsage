package com.devsage.feedback;

import com.devsage.feedback.FeedbackDtos.*;
import com.devsage.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Feedback", description = "Rate answers and measure quality")
public class FeedbackController {

    private final FeedbackService service;

    public FeedbackController(FeedbackService service) {
        this.service = service;
    }

    @Operation(summary = "Submit response feedback")
    @PostMapping("/api/v1/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    public FeedbackView submit(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody FeedbackRequest req) {
        return service.submit(me, req);
    }

    @Operation(summary = "Answer quality dashboard (admin)")
    @GetMapping("/api/v1/admin/feedback/summary")
    public FeedbackSummary summary() {
        return service.summary();
    }
}
