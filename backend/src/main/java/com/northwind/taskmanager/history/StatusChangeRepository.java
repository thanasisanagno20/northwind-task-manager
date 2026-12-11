// Package of this file: com.northwind.taskmanager.history.
package com.northwind.taskmanager.history;

// Spring Data JPA: load listed relations in the same query.
import org.springframework.data.jpa.repository.EntityGraph;
// Spring Data: ready-made CRUD repository.
import org.springframework.data.jpa.repository.JpaRepository;

// JDK: ordered collection.
import java.util.List;

// Declares the interface StatusChangeRepository (it implements/extends: JpaRepository<StatusChange, Long>).
public interface StatusChangeRepository extends JpaRepository<StatusChange, Long> {

    /** Oldest first; the id breaks ties between changes made in the same millisecond. */
    // Spring Data builds the SQL from the method name: find by task id, order by changedAt then id, ascending.
    // The entity graph loads the "changedBy" user in the same query (no extra query per row).
    @EntityGraph(attributePaths = "changedBy")
    // Query from the method name: changes of one task, oldest first.
    List<StatusChange> findByTaskIdOrderByChangedAtAscIdAsc(long taskId);
}
