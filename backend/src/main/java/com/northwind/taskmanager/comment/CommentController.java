package com.northwind.taskmanager.comment;

import com.northwind.taskmanager.security.Caller;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// All comment endpoints sit under a task: /api/tasks/{id}/comments.
@RestController
@RequestMapping("/api/tasks/{id}/comments")
class CommentController {

    private final CommentService commentService;

    CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    // GET: all comments of the task, oldest first.
    @GetMapping
    List<Comment> list(@PathVariable long id, Caller caller) {
        return commentService.commentsOn(id, caller);
    }

    /** 201 without a Location header: comments have no individual resource to point to. */
    // POST: add a comment; answers 201 Created with the new comment as body.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Comment add(@PathVariable long id, @Valid @RequestBody AddCommentRequest request, Caller caller) {
        return commentService.add(id, request, caller);
    }
}
