// Package of this file: com.northwind.taskmanager.user.
package com.northwind.taskmanager.user;

// Spring Data gives this interface ready-made methods (findById, save, ...) with no implementation code.
import org.springframework.data.jpa.repository.JpaRepository;
// Marks a query that changes data (insert/update/delete) instead of reading it.
import org.springframework.data.jpa.repository.Modifying;
// Lets us write the SQL ourselves.
import org.springframework.data.jpa.repository.Query;
// Connects a method parameter to a :name placeholder in the query.
import org.springframework.data.repository.query.Param;

// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

// Repository for AppUser rows whose primary key is a UUID.
public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    /**
     * Moves a username away from a stale row that still holds it. Keycloak may give a username to a new account
     * (new {@code sub}) after the old one was deleted; without this the unique constraint would turn that user's
     * first request into a 500. The stale row keeps its tasks and gets its own id as a placeholder username.
     */
    @Modifying
    // Native SQL. "cast(id as varchar)" gives the old row a unique placeholder name (its own id).
    // The condition "id <> :id" leaves the caller's own row alone.
    @Query(value = """
            update app_user set username = cast(id as varchar)
            where username = :username and id <> :id""", nativeQuery = true)
    void releaseUsername(@Param("id") UUID id, @Param("username") String username);

    /** Inserts or refreshes a user who has just made an authenticated request. */
    @Modifying
    // "on conflict (id) do update" is PostgreSQL's upsert: insert, or update when that id already exists.
    // "excluded" refers to the values we tried to insert.
    @Query(value = """
            insert into app_user (id, username, full_name, last_seen_at)
            values (:id, :username, :fullName, :seenAt)
            on conflict (id) do update
            set username = excluded.username, full_name = excluded.full_name, last_seen_at = excluded.last_seen_at""",
            nativeQuery = true)
    void upsertSeen(@Param("id") UUID id, @Param("username") String username, @Param("fullName") String fullName,
                    @Param("seenAt") Instant seenAt);

    /** Inserts or refreshes a user read from the Keycloak directory, leaving {@code last_seen_at} untouched. */
    @Modifying
    // Same upsert, but without last_seen_at: it is not part of the insert, so an existing value is preserved.
    @Query(value = """
            insert into app_user (id, username, full_name)
            values (:id, :username, :fullName)
            on conflict (id) do update
            set username = excluded.username, full_name = excluded.full_name""", nativeQuery = true)
    void upsertKnown(@Param("id") UUID id, @Param("username") String username, @Param("fullName") String fullName);
}
