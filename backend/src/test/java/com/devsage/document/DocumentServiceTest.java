package com.devsage.document;

import com.devsage.common.ApiException;
import com.devsage.config.DevSageProperties;
import com.devsage.knowledge.KnowledgeStore;
import com.devsage.security.AuthUser;
import com.devsage.security.Visibility;
import com.devsage.user.Role;
import com.devsage.user.User;
import com.devsage.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock DocumentRepository documents;
    @Mock UserRepository users;
    @Mock FileStorage storage;
    @Mock KnowledgeStore knowledge;
    @Mock ApplicationEventPublisher events;

    DocumentService service;
    final AuthUser engineer = new AuthUser(1L, "alice", Role.ENGINEER, "payments");
    final byte[] markdown = "# Runbook\n\nRestart the pod.".getBytes(StandardCharsets.UTF_8);

    @BeforeEach
    void setUp() {
        var props = new DevSageProperties(null, null, null,
                new DevSageProperties.Ingestion(1, 3, Duration.ofMinutes(5), Duration.ofSeconds(1), 300, 50, 16, 1_000_000),
                null, null);
        service = new DocumentService(documents, users, storage, new TextExtractor(), knowledge, events, props);
    }

    @Test
    void rejectsDuplicateUploadFromSameOwner() {
        Document existing = mock(Document.class);
        when(existing.getId()).thenReturn(42L);
        when(existing.getTitle()).thenReturn("Runbook");
        when(documents.findByOwnerIdAndSha256(eq(1L), anyString())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.upload(engineer, "runbook.md", markdown, null, Visibility.TEAM, null))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("#42")
                .satisfies(e -> assertThat(((ApiException) e).status()).isEqualTo(HttpStatus.CONFLICT));
        verify(storage, never()).save(any(), any());
    }

    @Test
    void storesNewUploadAsPendingAndPublishesEvent() {
        when(documents.findByOwnerIdAndSha256(eq(1L), anyString())).thenReturn(Optional.empty());
        when(storage.save(anyString(), any())).thenReturn("ab/abc");
        when(users.getReferenceById(1L)).thenReturn(new User("alice", "a@x.io", "h", null, Role.ENGINEER, "payments"));
        when(documents.save(any(Document.class))).thenAnswer(inv -> inv.getArgument(0));

        var view = service.upload(engineer, "runbook.md", markdown, null, Visibility.TEAM, null);

        assertThat(view.status()).isEqualTo(DocumentStatus.PENDING);
        assertThat(view.team()).isEqualTo("payments");
        assertThat(view.title()).isEqualTo("Runbook");
        verify(events).publishEvent(any(DocumentUploadedEvent.class));
    }

    @Test
    void rejectsUnsupportedFileTypes() {
        byte[] zip = {0x50, 0x4b, 0x03, 0x04, 0, 0, 0, 0};
        assertThatThrownBy(() -> service.upload(engineer, "archive.zip", zip, null, Visibility.PRIVATE, null))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).status()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE));
    }

    @Test
    void viewersCannotUpload() {
        var viewer = new AuthUser(2L, "v", Role.VIEWER, null);
        assertThatThrownBy(() -> service.upload(viewer, "a.md", markdown, null, Visibility.PRIVATE, null))
                .hasMessageContaining("Viewers");
    }

    @Test
    void onlyAdminsPublishOrganizationWide() {
        assertThatThrownBy(() -> DocumentService.resolveTeam(engineer, Visibility.ORGANIZATION, null))
                .hasMessageContaining("Only admins");
        assertThat(DocumentService.resolveTeam(new AuthUser(9L, "root", Role.ADMIN, null), Visibility.ORGANIZATION, null)).isNull();
    }

    @Test
    void engineersCannotShareWithAnotherTeam() {
        assertThatThrownBy(() -> DocumentService.resolveTeam(engineer, Visibility.TEAM, "auth"))
                .hasMessageContaining("own team");
    }
}
