package com.devsage.security;

/** Who may retrieve a knowledge source. Enforced in the retrieval SQL, not only in the UI. */
public enum Visibility {
    /** Everyone in the organization. */
    ORGANIZATION,
    /** Members of the owning team. */
    TEAM,
    /** Only the owner (and admins). */
    PRIVATE
}
