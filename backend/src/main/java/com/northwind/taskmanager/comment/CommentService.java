package com.northwind.taskmanager.comment;

import com.northwind.taskmanager.security.Caller;
import com.northwind.taskmanager.task.Task;
import com.northwind.taskmanager.task.TaskAccess;
import com.northwind.taskmanager.user.AppUserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Comments on tasks (BON-04). An assigner may read and write comments on any task, an assignee only on tasks assigned
 * to them; for any other task the caller gets 404, as for the task itself (SEC-05).
 */
@Service
public class CommentService {

    private final TaskAccess taskAccess;
    private final TaskCommentRepository commentRepository;
    private final AppUserRepository userRepository;
    private final Clock clock;

    CommentService(TaskAccess taskAccess, TaskCommentRepository commentRepository, AppUserRepository userRepository,
                   Clock clock) {
        this.taskAccess = taskAccess;
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    // Lists the comments of a task the caller may see.
    @PreAuthorize("hasAnyRole('ASSIGNER', 'ASSIGNEE')")
    @Transactional(readOnly = true)
    public List<Comment> commentsOn(long taskId, Caller caller) {
        // Same visibility rule as for the task (404 when not allowed).
        taskAccess.require(taskId, caller);
        return commentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(taskId).stream()
                .map(Comment::from)
                .toList();
    }

    // Adds a comment written by the caller to a task the caller may see.
    @PreAuthorize("hasAnyRole('ASSIGNER', 'ASSIGNEE')")
    @Transactional
    public Comment add(long taskId, AddCommentRequest request, Caller caller) {
        Task task = taskAccess.require(taskId, caller);
        // The author and time come from the server, never from the request body.
        // Truncating to milliseconds keeps the created value equal to what a later read returns.
        TaskComment comment = new TaskComment(task, userRepository.getReferenceById(caller.id()), request.body(),
                clock.instant().truncatedTo(ChronoUnit.MILLIS));
        return Comment.from(commentRepository.save(comment));
    }
}
