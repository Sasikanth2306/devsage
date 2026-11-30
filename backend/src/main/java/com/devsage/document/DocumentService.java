package com.devsage.document;

import com.devsage.common.ApiException;
import com.devsage.config.DevSageProperties;
import com.devsage.document.DocumentDtos.*;
import com.devsage.knowledge.KnowledgeStore;
import com.devsage.knowledge.SourceAccess;
import com.devsage.knowledge.SourceType;
import com.devsage.security.AuthUser;
import com.devsage.security.Visibility;
import com.devsage.user.Role;
import com.devsage.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

@Service
public class DocumentService {

    private final DocumentRepository documents;
    private final UserRepository users;
    private final FileStorage storage;
    private final TextExtractor extractor;
    private final KnowledgeStore knowledge;
    private final ApplicationEventPublisher events;
    private final long maxBytes;

    public DocumentService(DocumentRepository documents, UserRepository users, FileStorage storage,
                           TextExtractor extractor, KnowledgeStore knowledge, ApplicationEventPublisher events,
                           DevSageProperties props) {
        this.documents = documents;
        this.users = users;
        this.storage = storage;
        this.extractor = extractor;
        this.knowledge = knowledge;
        this.events = events;
        this.maxBytes = props.ingestion().maxFileBytes();
    }

    /** Validates and stores the upload, then returns immediately. Processing happens asynchronously. */
    @Transactional
    public DocumentView upload(AuthUser me, String filename, byte[] bytes, String title, Visibility visibility, String team) {
        requireUploader(me);
        if (bytes.length == 0) throw ApiException.badRequest("File is empty");
        if (bytes.length > maxBytes) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "File is too large");
        String name = filename == null || filename.isBlank() ? "upload" : filename;
        String type = extractor.detect(bytes, name);
        if (!TextExtractor.SUPPORTED_TYPES.contains(type)) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Unsupported file type " + type + ". Upload PDF, TXT or Markdown.");
        }
        Visibility vis = visibility == null ? Visibility.TEAM : visibility;
        String effectiveTeam = resolveTeam(me, vis, team);

        String sha = sha256(bytes);
        documents.findByOwnerIdAndSha256(me.id(), sha).ifPresent(existing -> {
            throw ApiException.conflict("You already uploaded this file as document #" + existing.getId()
                    + " (\"" + existing.getTitle() + "\")");
        });

        String path = storage.save(sha, bytes);
        String docTitle = title != null && !title.isBlank() ? title.trim() : defaultTitle(name, type, bytes);
        Document doc = documents.save(new Document(users.getReferenceById(me.id()), docTitle, name, type,
                bytes.length, sha, path, vis, effectiveTeam));
        events.publishEvent(new DocumentUploadedEvent(doc.getId()));
        return DocumentView.of(doc);
    }

    @Transactional(readOnly = true)
    public List<DocumentView> list(AuthUser me) {
        return documents.findVisible(me.id(), me.team(), me.isAdmin()).stream().map(DocumentView::of).toList();
    }

    @Transactional(readOnly = true)
    public DocumentView get(AuthUser me, Long id) {
        return DocumentView.of(readable(me, id));
    }

    @Transactional(readOnly = true)
    public StatusView status(AuthUser me, Long id) {
        return StatusView.of(readable(me, id));
    }

    @Transactional
    public DocumentView retry(AuthUser me, Long id) {
        Document doc = manageable(me, id);
        if (doc.getStatus() == DocumentStatus.READY || doc.getStatus() == DocumentStatus.PROCESSING) {
            throw ApiException.conflict("Document is " + doc.getStatus().name().toLowerCase() + "; nothing to retry");
        }
        doc.resetForRetry();
        events.publishEvent(new DocumentUploadedEvent(doc.getId()));
        return DocumentView.of(doc);
    }

    /** Changing visibility updates the chunk rows too, so retrieval respects the new rule immediately. */
    @Transactional
    public DocumentView updateAccess(AuthUser me, Long id, UpdateAccessRequest req) {
        Document doc = manageable(me, id);
        doc.setVisibility(req.visibility());
        doc.setTeam(resolveTeam(me, req.visibility(), req.team()));
        if (req.title() != null && !req.title().isBlank()) doc.setTitle(req.title().trim());
        knowledge.updateAccess(SourceType.DOCUMENT, doc.getId(), doc.getTitle(),
                new SourceAccess(doc.getOwner().getId(), doc.getTeam(), doc.getVisibility()));
        return DocumentView.of(doc);
    }

    @Transactional
    public void delete(AuthUser me, Long id) {
        Document doc = manageable(me, id);
        knowledge.deleteSource(SourceType.DOCUMENT, doc.getId());
        if (!documents.existsBySha256AndIdNot(doc.getSha256(), doc.getId())) {
            storage.deleteQuietly(doc.getStoragePath());
        }
        documents.delete(doc);
    }

    // --- rules ---

    private Document readable(AuthUser me, Long id) {
        Document doc = documents.findById(id).orElseThrow(() -> ApiException.notFound("Document"));
        // 404 rather than 403, so users cannot probe for documents they cannot see.
        if (!me.scope().canRead(doc.getVisibility(), doc.getOwner().getId(), doc.getTeam())) {
            throw ApiException.notFound("Document");
        }
        return doc;
    }

    private Document manageable(AuthUser me, Long id) {
        Document doc = readable(me, id);
        if (!me.isAdmin() && !doc.getOwner().getId().equals(me.id())) {
            throw ApiException.forbidden("Only the owner or an admin can change this document");
        }
        return doc;
    }

    private static void requireUploader(AuthUser me) {
        if (me.role() == Role.VIEWER) throw ApiException.forbidden("Viewers cannot upload documents");
    }

    static String resolveTeam(AuthUser me, Visibility vis, String requestedTeam) {
        return switch (vis) {
            case ORGANIZATION -> {
                if (!me.isAdmin()) throw ApiException.forbidden("Only admins can publish organization-wide documents");
                yield null;
            }
            case PRIVATE -> null;
            case TEAM -> {
                String team = requestedTeam == null || requestedTeam.isBlank() ? me.team() : requestedTeam.trim().toLowerCase();
                if (team == null) throw ApiException.badRequest("Join a team first, or choose PRIVATE visibility");
                if (!me.isAdmin() && !team.equals(me.team())) {
                    throw ApiException.forbidden("You can only share documents with your own team");
                }
                yield team;
            }
        };
    }

    static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Markdown documents are titled by their first heading; everything else by the file name. */
    static String defaultTitle(String filename, String type, byte[] bytes) {
        if ("text/markdown".equals(type)) {
            String heading = new String(bytes, java.nio.charset.StandardCharsets.UTF_8).lines()
                    .filter(l -> l.startsWith("# ")).map(l -> l.substring(2).strip()).findFirst().orElse(null);
            if (heading != null && !heading.isEmpty()) return heading.length() > 255 ? heading.substring(0, 255) : heading;
        }
        return stripExtension(filename);
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
