// Package of this file: com.northwind.taskmanager.user.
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
// Declares the class AppUser.
public class AppUser {

    // Primary key: the Keycloak user id (UUID), not an auto-generated number, so ids match across systems.
    @Id
    // Field id of type UUID.
    private UUID id;

    // Login name; NOT NULL in the database. It also has a unique constraint (see the SQL migration).
    @Column(nullable = false)
    // Field username of type String.
    private String username;

    // Display name, stored in column full_name (Java uses camelCase, SQL uses snake_case).
    @Column(name = "full_name", nullable = false)
    // Field fullName of type String.
    private String fullName;

    // When the user last made a request; null for users known only from the Keycloak directory.
    @Column(name = "last_seen_at")
    // Field lastSeenAt of type Instant.
    private Instant lastSeenAt;

    // Method: app user.
    protected AppUser() {
        // for JPA
        // JPA needs a no-argument constructor to create instances when reading rows; protected keeps others away.
    }

    // Used by tests and the seeder to build an instance in code.
    public AppUser(UUID id, String username, String fullName) {
        // Stores id in the field id.
        this.id = id;
        // Stores username in the field username.
        this.username = username;
        // Stores fullName in the field fullName.
        this.fullName = fullName;
    }

    // Getters only: there are no setters because this entity is never modified through JPA.
    public UUID getId() {
        // Gives the value of id back to the caller.
        return id;
    }

    // Getter: lets other classes read username.
    public String getUsername() {
        // Gives the value of username back to the caller.
        return username;
    }

    // Getter: lets other classes read full name.
    public String getFullName() {
        // Gives the value of fullName back to the caller.
        return fullName;
    }

    // Getter: lets other classes read last seen at.
    public Instant getLastSeenAt() {
        // Gives the value of lastSeenAt back to the caller.
        return lastSeenAt;
    }
}
