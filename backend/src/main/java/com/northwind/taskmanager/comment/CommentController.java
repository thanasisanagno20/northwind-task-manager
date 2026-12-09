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

@RestController
@RequestMapping("/api/tasks/{id}/comments")
class CommentController {

    private final CommentService commentService;

    CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @GetMapping
    List<Comment> list(@PathVariable long id, Caller caller) {
        return commentService.commentsOn(id, caller);
    }

    /** 201 without a Location header: comments have no individual resource to point to. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Comment add(@PathVariable long id, @Valid @RequestBody AddCommentRequest request, Caller caller) {
        return commentService.add(id, request, caller);
    }
}
