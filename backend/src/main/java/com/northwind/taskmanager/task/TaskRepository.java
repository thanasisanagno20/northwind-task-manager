package com.northwind.taskmanager.task;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    /** Newest first (FR-12); the id breaks ties between tasks created in the same millisecond. */
    Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    /** Loads assignee and creator in the same query, since every task DTO shows both. */
    @Override
    @EntityGraph(attributePaths = {"assignee", "createdBy"})
    List<Task> findAll(Specification<Task> specification, Sort sort);

    @Override
    @EntityGraph(attributePaths = {"assignee", "createdBy"})
    Optional<Task> findOne(Specification<Task> specification);
}
