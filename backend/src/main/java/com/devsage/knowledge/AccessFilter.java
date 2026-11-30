package com.devsage.knowledge;

import com.devsage.security.AccessScope;

import java.util.Map;

/**
 * Builds the SQL predicate that limits retrieval to chunks the caller may read. Applied to both the vector and the
 * keyword query, so unauthorized text never reaches ranking, the prompt, or the response.
 */
public final class AccessFilter {
    private AccessFilter() {}

    public record Sql(String predicate, Map<String, Object> params) {}

    public static Sql forScope(AccessScope scope) {
        if (scope.admin()) {
            return new Sql("TRUE", Map.of());
        }
        if (scope.team() == null) {
            return new Sql("(c.visibility = 'ORGANIZATION' OR c.owner_id = :accessUserId)",
                    Map.of("accessUserId", scope.userId()));
        }
        return new Sql("(c.visibility = 'ORGANIZATION' OR c.owner_id = :accessUserId "
                + "OR (c.visibility = 'TEAM' AND c.team = :accessTeam))",
                Map.of("accessUserId", scope.userId(), "accessTeam", scope.team()));
    }
}
