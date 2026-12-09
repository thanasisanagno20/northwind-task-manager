package com.northwind.taskmanager.history;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StatusChangeRepository extends JpaRepository<StatusChange, Long> {

    /** Oldest first; the id breaks ties between changes made in the same millisecond. */
    // Spring Data builds the SQL from the method name: find by task id, order by changedAt then id, ascending.
    // The entity graph loads the "changedBy" user in the same query (no extra query per row).
    @EntityGraph(attributePaths = "changedBy")
    List<StatusChange> findByTaskIdOrderByChangedAtAscIdAsc(long taskId);
}
