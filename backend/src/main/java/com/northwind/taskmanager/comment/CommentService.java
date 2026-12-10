package com.northwind.taskmanager.comment;

// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Our own class Task (package task).
import com.northwind.taskmanager.task.Task;
// Our own class TaskAccess (package task).
import com.northwind.taskmanager.task.TaskAccess;
// Our own class AppUserRepository (package user).
import com.northwind.taskmanager.user.AppUserRepository;
// Spring Security: role check before a method runs.
import org.springframework.security.access.prepost.PreAuthorize;
// Spring: managed bean holding business logic.
import org.springframework.stereotype.Service;
// Spring: the whole method runs in one transaction.
import org.springframework.transaction.annotation.Transactional;

// JDK: source of the current time, replaceable in tests.
import java.time.Clock;
// JDK: units of time (days, seconds ...).
import java.time.temporal.ChronoUnit;
// JDK: ordered collection.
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
