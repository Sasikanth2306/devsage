package com.devsage.security;

/**
 * What a user may read. A source is readable if it is ORGANIZATION-wide, owned by the user, or TEAM-visible to the
 * user's team. Admins read everything.
 */
public record AccessScope(Long userId, String team, boolean admin) {

    public static AccessScope system() { return new AccessScope(null, null, true); }

    public boolean canRead(Visibility visibility, Long ownerId, String ownerTeam) {
        if (admin) return true;
        return switch (visibility) {
            case ORGANIZATION -> true;
            case PRIVATE -> userId != null && userId.equals(ownerId);
            case TEAM -> (userId != null && userId.equals(ownerId)) || (team != null && team.equals(ownerTeam));
        };
    }
}
