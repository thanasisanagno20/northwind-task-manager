package com.northwind.taskmanager.comment;

// Spring Data JPA: load listed relations in the same query.
import org.springframework.data.jpa.repository.EntityGraph;
// Spring Data: ready-made CRUD repository.
import org.springframework.data.jpa.repository.JpaRepository;

// JDK: ordered collection.
import java.util.List;

public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    /** Oldest first; the id breaks ties between comments posted in the same millisecond. */
    // Query generated from the method name; the author is loaded in the same query.
    @EntityGraph(attributePaths = "author")
    List<TaskComment> findByTaskIdOrderByCreatedAtAscIdAsc(long taskId);
}
