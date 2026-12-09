package com.northwind.taskmanager.history;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StatusChangeRepository extends JpaRepository<StatusChange, Long> {

    /** Oldest first; the id breaks ties between changes made in the same millisecond. */
    @EntityGraph(attributePaths = "changedBy")
    List<StatusChange> findByTaskIdOrderByChangedAtAscIdAsc(long taskId);
}
