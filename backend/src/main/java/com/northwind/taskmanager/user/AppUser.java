package com.northwind.taskmanager.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Local mirror of a Keycloak user. Keycloak stays the source of truth; rows are written only through the upserts in
 * {@link AppUserRepository}, so the entity is read-only.
 */
@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String username;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    protected AppUser() {
        // for JPA
    }

    public AppUser(UUID id, String username, String fullName) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
    }

    public UUID getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }
}
