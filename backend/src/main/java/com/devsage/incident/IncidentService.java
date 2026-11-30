package com.devsage.incident;

import com.devsage.common.ApiException;
import com.devsage.conversation.ConversationRepository;
import com.devsage.incident.IncidentDtos.*;
import com.devsage.security.AuthUser;
import com.devsage.security.Visibility;
import com.devsage.user.Role;
import com.devsage.user.UserRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class IncidentService {

    private final IncidentRepository incidents;
    private final UserRepository users;
    private final ConversationRepository conversations;
    private final IncidentIndexer indexer;

    public IncidentService(IncidentRepository incidents, UserRepository users, ConversationRepository conversations,
                           IncidentIndexer indexer) {
        this.incidents = incidents;
        this.users = users;
        this.conversations = conversations;
        this.indexer = indexer;
    }

    @Transactional
    public IncidentView create(AuthUser me, CreateIncidentRequest req) {
        if (me.role() == Role.VIEWER) throw ApiException.forbidden("Viewers cannot open incidents");
        Visibility vis = req.visibility() != null ? req.visibility() : (me.team() != null ? Visibility.TEAM : Visibility.ORGANIZATION);
        if (vis == Visibility.TEAM && me.team() == null) throw ApiException.badRequest("Join a team to file team-only incidents");
        var conversation = req.conversationId() == null ? null
                : conversations.findByIdAndOwnerId(req.conversationId(), me.id())
                        .orElseThrow(() -> ApiException.notFound("Conversation"));
        Incident i = incidents.save(new Incident(req.title().strip(), req.service().strip().toLowerCase(),
                req.severity(), blankToNull(req.errorMessage()), blankToNull(req.symptoms()), vis,
                vis == Visibility.TEAM ? me.team() : null, users.getReferenceById(me.id()), conversation));
        reindex(i);
        return IncidentView.of(i);
    }

    @Transactional(readOnly = true)
    public List<IncidentView> list(AuthUser me, Incident.Status status) {
        return incidents.findVisible(me.id(), me.team(), me.isAdmin(), status).stream().map(IncidentView::of).toList();
    }

    @Transactional(readOnly = true)
    public IncidentView get(AuthUser me, Long id) {
        return IncidentView.of(readable(me, id));
    }

    /** Resolving with a root cause and resolution is what turns an incident into reusable knowledge. */
    @Transactional
    public IncidentView update(AuthUser me, Long id, UpdateIncidentRequest req) {
        Incident i = readable(me, id);
        boolean sameTeam = i.getTeam() != null && i.getTeam().equals(me.team());
        if (!me.isAdmin() && !i.getCreatedBy().getId().equals(me.id()) && !sameTeam) {
            throw ApiException.forbidden("Only the reporter, their team or an admin can update this incident");
        }
        if (req.title() != null && !req.title().isBlank()) i.setTitle(req.title().strip());
        if (req.severity() != null) i.setSeverity(req.severity());
        if (req.symptoms() != null) i.setSymptoms(blankToNull(req.symptoms()));
        if (req.rootCause() != null) i.setRootCause(blankToNull(req.rootCause()));
        if (req.resolution() != null) i.setResolution(blankToNull(req.resolution()));
        if (req.status() != null) {
            if (req.status() == Incident.Status.RESOLVED && i.getResolution() == null) {
                throw ApiException.badRequest("Add a resolution before resolving, so others can learn from it");
            }
            i.setStatus(req.status());
        }
        reindex(i);
        return IncidentView.of(i);
    }

    /** Clears indexedAt first, so a failed attempt is picked up by {@link #retryIndexing()}. */
    private void reindex(Incident i) {
        i.setIndexedAt(null);
        if (indexer.index(i)) i.setIndexedAt(Instant.now());
    }

    @Scheduled(fixedDelayString = "${devsage.ingestion.sweep-interval:15s}", initialDelayString = "30s")
    @Transactional
    public void retryIndexing() {
        for (Incident i : incidents.findTop20ByIndexedAtIsNullOrderByUpdatedAtAsc()) {
            if (!indexer.index(i)) return; // provider still down; try again next sweep
            i.setIndexedAt(Instant.now());
        }
    }

    Incident readable(AuthUser me, Long id) {
        Incident i = incidents.findById(id).orElseThrow(() -> ApiException.notFound("Incident"));
        if (!me.scope().canRead(i.getVisibility(), i.getCreatedBy().getId(), i.getTeam())) {
            throw ApiException.notFound("Incident");
        }
        return i;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
