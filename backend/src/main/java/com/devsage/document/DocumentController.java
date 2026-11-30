package com.devsage.document;

import com.devsage.common.ApiException;
import com.devsage.document.DocumentDtos.*;
import com.devsage.security.AuthUser;
import com.devsage.security.Visibility;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/documents")
@Tag(name = "Documents", description = "Upload and manage knowledge documents")
public class DocumentController {

    private final DocumentService service;

    public DocumentController(DocumentService service) {
        this.service = service;
    }

    @Operation(summary = "Upload a PDF, TXT or Markdown document. Returns 202; processing runs in the background.")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public DocumentView upload(@AuthenticationPrincipal AuthUser me,
                               @RequestParam("file") MultipartFile file,
                               @RequestParam(value = "title", required = false) String title,
                               @RequestParam(value = "visibility", required = false) Visibility visibility,
                               @RequestParam(value = "team", required = false) String team) {
        try {
            return service.upload(me, file.getOriginalFilename(), file.getBytes(), title, visibility, team);
        } catch (IOException e) {
            throw ApiException.badRequest("Could not read upload");
        }
    }

    @Operation(summary = "List documents you can access")
    @GetMapping
    public List<DocumentView> list(@AuthenticationPrincipal AuthUser me) {
        return service.list(me);
    }

    @GetMapping("/{id}")
    public DocumentView get(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return service.get(me, id);
    }

    @Operation(summary = "Check document processing status")
    @GetMapping("/{id}/status")
    public StatusView status(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return service.status(me, id);
    }

    @Operation(summary = "Retry a failed document")
    @PostMapping("/{id}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public DocumentView retry(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        return service.retry(me, id);
    }

    @Operation(summary = "Change title, visibility or team")
    @PatchMapping("/{id}")
    public DocumentView update(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                               @Valid @RequestBody UpdateAccessRequest req) {
        return service.updateAccess(me, id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        service.delete(me, id);
    }
}
