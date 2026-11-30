package com.devsage.user;

public enum Role {
    /** Manages users, publishes organization-wide knowledge, runs evaluations. */
    ADMIN,
    /** Asks questions, uploads team/private documents, files incidents. */
    ENGINEER,
    /** Read-only: asks questions and gives feedback. */
    VIEWER
}
