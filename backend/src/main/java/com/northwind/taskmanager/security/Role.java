// Package of this file: com.northwind.taskmanager.security.
package com.northwind.taskmanager.security;

// JDK: a value that may be absent.
import java.util.Optional;

/** Application roles, backed by the Keycloak realm roles of the same name in lower case. */
public enum Role {
    // May create, edit, delete and reassign tasks and change any status.
    ASSIGNER,
    // May only see their own tasks and move them along the allowed status transitions.
    ASSIGNEE;

    // Spring Security's convention: role checks look for authorities that start with "ROLE_".
    private static final String AUTHORITY_PREFIX = "ROLE_";

    /** Spring Security authority, so rules can use {@code hasRole("ASSIGNER")}. */
    public String authority() {
        // name() is the constant's name, e.g. "ASSIGNER" -> "ROLE_ASSIGNER".
        return AUTHORITY_PREFIX + name();
    }

    // Finds our role for the text Keycloak sent ("assigner"); empty when it is a role we do not use.
    public static Optional<Role> fromRealmRole(String realmRole) {
        // Only two constants, so a simple loop is clearer than a lookup map.
        for (Role role : values()) {
            // Case-insensitive because Keycloak role names are lower case and our constants are upper case.
            if (role.name().equalsIgnoreCase(realmRole)) {
                // Gives back Optional.of(role).
                return Optional.of(role);
            }
        }
        // Gives back Optional.empty().
        return Optional.empty();
    }
}
