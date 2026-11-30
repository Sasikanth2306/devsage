package com.devsage.conversation;

import com.devsage.conversation.ConversationDtos.*;
import com.devsage.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/conversations")
@Tag(name = "Conversations", description = "Ask technical questions and keep history")
public class ConversationController {

    private final ConversationService service;

    public ConversationController(ConversationService service) {
        this.service = service;
    }

    @Operation(summary = "Create a conversation")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationView create(@AuthenticationPrincipal AuthUser me,
                                   @Valid @RequestBody(required = false) CreateConversationRequest req) {
        return service.create(me, req == null ? null : req.title());
    }

    @GetMapping
    public List<ConversationView> list(@AuthenticationPrincipal AuthUser me) {
        return service.list(me);
    }

    @Operation(summary = "Ask a technical question; returns a grounded answer with citations")
    @PostMapping("/{id}/messages")
    public AskResponse ask(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                           @Valid @RequestBody AskRequest req) {
        return service.ask(me, id, req.content().strip());
    }

    @Operation(summary = "Retrieve conversation history")
    @GetMapping("/{id}/messages")
    public List<MessageView> messages(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return service.messages(me, id);
    }

    @PatchMapping("/{id}")
    public ConversationView rename(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                   @Valid @RequestBody RenameRequest req) {
        return service.rename(me, id, req.title());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        service.delete(me, id);
    }
}
