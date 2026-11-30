package com.devsage.knowledge;

import com.devsage.security.Visibility;

/** Access attributes copied onto every chunk of a source. */
public record SourceAccess(Long ownerId, String team, Visibility visibility) {}
