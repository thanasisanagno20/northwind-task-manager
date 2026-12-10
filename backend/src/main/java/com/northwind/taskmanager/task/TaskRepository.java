package com.northwind.taskmanager.task;

// Spring Data: sort order of a query.
import org.springframework.data.domain.Sort;
// A Specification is a reusable piece of a WHERE clause that can be combined with others.
import org.springframework.data.jpa.domain.Specification;
// Tells JPA which related entities to load in the same SQL query (avoids one extra query per row).
import org.springframework.data.jpa.repository.EntityGraph;
// Spring Data: ready-made CRUD repository.
import org.springframework.data.jpa.repository.JpaRepository;
// Adds findAll(spec)/findOne(spec) methods that accept Specifications.
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

// JDK: ordered collection.
import java.util.List;
// JDK: a value that may be absent.
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    /** Newest first (FR-12); the id breaks ties between tasks created in the same millisecond. */
    Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    /** Loads assignee and creator in the same query, since every task DTO shows both. */
    // Without the entity graph, showing 200 tasks would run 1 + 200 + 200 queries (the "N+1 problem").
    @Override
    @EntityGraph(attributePaths = {"assignee", "createdBy"})
    List<Task> findAll(Specification<Task> specification, Sort sort);

    // Same optimisation for loading a single task.
    @Override
    @EntityGraph(attributePaths = {"assignee", "createdBy"})
    Optional<Task> findOne(Specification<Task> specification);
}
