package com.devsage.security;

import com.devsage.user.Role;

/** The authenticated principal placed in the SecurityContext by {@link JwtAuthFilter}. */
public record AuthUser(Long id, String username, Role role, String team) {

    public boolean isAdmin() { return role == Role.ADMIN; }

    public AccessScope scope() { return new AccessScope(id, team, isAdmin()); }
}
