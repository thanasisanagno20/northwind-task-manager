// Package of this file: com.northwind.taskmanager.comment.
package com.northwind.taskmanager.comment;

// Spring Data JPA: load listed relations in the same query.
import org.springframework.data.jpa.repository.EntityGraph;
// Spring Data: ready-made CRUD repository.
import org.springframework.data.jpa.repository.JpaRepository;

// JDK: ordered collection.
import java.util.List;

// Declares the interface TaskCommentRepository (it implements/extends: JpaRepository<TaskComment, Long>).
public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    /** Oldest first; the id breaks ties between comments posted in the same millisecond. */
    // Query generated from the method name; the author is loaded in the same query.
    @EntityGraph(attributePaths = "author")
    // Query generated from the method name: comments of one task, oldest first, id as tie-breaker.
    List<TaskComment> findByTaskIdOrderByCreatedAtAscIdAsc(long taskId);
}
