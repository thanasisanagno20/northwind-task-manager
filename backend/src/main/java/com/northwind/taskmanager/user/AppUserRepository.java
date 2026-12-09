package com.northwind.taskmanager.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    /**
     * Moves a username away from a stale row that still holds it. Keycloak may give a username to a new account
     * (new {@code sub}) after the old one was deleted; without this the unique constraint would turn that user's
     * first request into a 500. The stale row keeps its tasks and gets its own id as a placeholder username.
     */
    @Modifying
    @Query(value = """
            update app_user set username = cast(id as varchar)
            where username = :username and id <> :id""", nativeQuery = true)
    void releaseUsername(@Param("id") UUID id, @Param("username") String username);

    /** Inserts or refreshes a user who has just made an authenticated request. */
    @Modifying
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
    @Query(value = """
            insert into app_user (id, username, full_name)
            values (:id, :username, :fullName)
            on conflict (id) do update
            set username = excluded.username, full_name = excluded.full_name""", nativeQuery = true)
    void upsertKnown(@Param("id") UUID id, @Param("username") String username, @Param("fullName") String fullName);
}
