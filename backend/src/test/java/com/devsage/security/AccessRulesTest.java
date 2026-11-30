package com.devsage.security;

import com.devsage.knowledge.AccessFilter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AccessRulesTest {

    final AccessScope alicePayments = new AccessScope(1L, "payments", false);

    @Test
    void organizationDocumentsAreReadableByEveryone() {
        assertThat(alicePayments.canRead(Visibility.ORGANIZATION, 99L, null)).isTrue();
    }

    @Test
    void privateDocumentsAreOwnerOnly() {
        assertThat(alicePayments.canRead(Visibility.PRIVATE, 1L, null)).isTrue();
        assertThat(alicePayments.canRead(Visibility.PRIVATE, 2L, null)).isFalse();
    }

    @Test
    void teamDocumentsAreReadableByTeamMembers() {
        assertThat(alicePayments.canRead(Visibility.TEAM, 2L, "payments")).isTrue();
        assertThat(alicePayments.canRead(Visibility.TEAM, 2L, "auth")).isFalse();
    }

    @Test
    void adminsReadEverything() {
        assertThat(AccessScope.system().canRead(Visibility.PRIVATE, 5L, "x")).isTrue();
    }

    @Test
    void sqlFilterBindsUserAndTeam() {
        var sql = AccessFilter.forScope(alicePayments);
        assertThat(sql.predicate()).contains("c.visibility = 'ORGANIZATION'", "c.owner_id = :accessUserId",
                "c.team = :accessTeam");
        assertThat(sql.params()).containsEntry("accessUserId", 1L).containsEntry("accessTeam", "payments");
    }

    @Test
    void sqlFilterWithoutTeamNeverMatchesTeamDocuments() {
        var sql = AccessFilter.forScope(new AccessScope(3L, null, false));
        assertThat(sql.predicate()).doesNotContain("TEAM");
    }

    @Test
    void adminFilterIsUnrestricted() {
        assertThat(AccessFilter.forScope(AccessScope.system()).predicate()).isEqualTo("TRUE");
    }
}
