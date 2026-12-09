package com.northwind.taskmanager.security;

import java.util.Optional;

/** Application roles, backed by the Keycloak realm roles of the same name in lower case. */
public enum Role {
    ASSIGNER,
    ASSIGNEE;

    private static final String AUTHORITY_PREFIX = "ROLE_";

    /** Spring Security authority, so rules can use {@code hasRole("ASSIGNER")}. */
    public String authority() {
        return AUTHORITY_PREFIX + name();
    }

    public static Optional<Role> fromRealmRole(String realmRole) {
        for (Role role : values()) {
            if (role.name().equalsIgnoreCase(realmRole)) {
                return Optional.of(role);
            }
        }
        return Optional.empty();
    }
}
