package com.northwind.taskmanager.comment;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    /** Oldest first; the id breaks ties between comments posted in the same millisecond. */
    // Query generated from the method name; the author is loaded in the same query.
    @EntityGraph(attributePaths = "author")
    List<TaskComment> findByTaskIdOrderByCreatedAtAscIdAsc(long taskId);
}
