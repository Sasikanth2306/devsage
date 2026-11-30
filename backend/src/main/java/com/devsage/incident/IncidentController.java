package com.devsage.incident;

import com.devsage.incident.IncidentDtos.*;
import com.devsage.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Incidents", description = "Incident records and the troubleshooting workflow")
public class IncidentController {

    private final IncidentService incidents;
    private final TroubleshootingService troubleshooting;

    public IncidentController(IncidentService incidents, TroubleshootingService troubleshooting) {
        this.incidents = incidents;
        this.troubleshooting = troubleshooting;
    }

    @Operation(summary = "Get a cited troubleshooting plan for an error, using similar incidents and runbooks")
    @PostMapping("/api/v1/troubleshoot")
    public TroubleshootResponse troubleshoot(@AuthenticationPrincipal AuthUser me,
                                             @Valid @RequestBody TroubleshootRequest req) {
        return troubleshooting.troubleshoot(me, req);
    }

    @Operation(summary = "Open an incident")
    @PostMapping("/api/v1/incidents")
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentView create(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody CreateIncidentRequest req) {
        return incidents.create(me, req);
    }

    @GetMapping("/api/v1/incidents")
    public List<IncidentView> list(@AuthenticationPrincipal AuthUser me,
                                   @RequestParam(required = false) Incident.Status status) {
        return incidents.list(me, status);
    }

    @GetMapping("/api/v1/incidents/{id}")
    public IncidentView get(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return incidents.get(me, id);
    }

    @Operation(summary = "Update an incident; resolving it adds it to the searchable incident history")
    @PatchMapping("/api/v1/incidents/{id}")
    public IncidentView update(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                               @Valid @RequestBody UpdateIncidentRequest req) {
        return incidents.update(me, id, req);
    }
}
