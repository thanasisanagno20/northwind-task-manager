package com.northwind.taskmanager.user;

// JPA annotations: they describe how this class maps to a database table.
import jakarta.persistence.Column;
// JPA: marks a class as a database table row.
import jakarta.persistence.Entity;
// JPA: marks the primary key field.
import jakarta.persistence.Id;
// JPA: names the database table of an entity.
import jakarta.persistence.Table;

// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

/**
 * Local mirror of a Keycloak user. Keycloak stays the source of truth; rows are written only through the upserts in
 * {@link AppUserRepository}, so the entity is read-only.
 */
// An entity is a class whose instances are rows of a table.
@Entity
// The table name in PostgreSQL.
@Table(name = "app_user")
public class AppUser {

    // Primary key: the Keycloak user id (UUID), not an auto-generated number, so ids match across systems.
    @Id
    private UUID id;

    // Login name; NOT NULL in the database. It also has a unique constraint (see the SQL migration).
    @Column(nullable = false)
    private String username;

    // Display name, stored in column full_name (Java uses camelCase, SQL uses snake_case).
    @Column(name = "full_name", nullable = false)
    private String fullName;

    // When the user last made a request; null for users known only from the Keycloak directory.
    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    protected AppUser() {
        // for JPA
        // JPA needs a no-argument constructor to create instances when reading rows; protected keeps others away.
    }

    // Used by tests and the seeder to build an instance in code.
    public AppUser(UUID id, String username, String fullName) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
    }

    // Getters only: there are no setters because this entity is never modified through JPA.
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
