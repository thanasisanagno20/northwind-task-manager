// Package of this file: com.northwind.taskmanager.comment.
package com.northwind.taskmanager.comment;

// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Bean Validation: validate this object (and its nested fields).
import jakarta.validation.Valid;
// Spring: HTTP status codes.
import org.springframework.http.HttpStatus;
// Spring MVC: handles HTTP GET.
import org.springframework.web.bind.annotation.GetMapping;
// Spring MVC: value taken from the URL path.
import org.springframework.web.bind.annotation.PathVariable;
// Spring MVC: handles HTTP POST.
import org.springframework.web.bind.annotation.PostMapping;
// Spring MVC: JSON body bound to an object.
import org.springframework.web.bind.annotation.RequestBody;
// Spring MVC: base path of a controller.
import org.springframework.web.bind.annotation.RequestMapping;
// Spring MVC: fixed HTTP status of a method.
import org.springframework.web.bind.annotation.ResponseStatus;
// Spring MVC: controller that returns JSON.
import org.springframework.web.bind.annotation.RestController;

// JDK: ordered collection.
import java.util.List;

// All comment endpoints sit under a task: /api/tasks/{id}/comments.
@RestController
// Base URL path of every method in this controller: "/api/tasks/{id}/comments".
@RequestMapping("/api/tasks/{id}/comments")
// Declares the class CommentController.
class CommentController {

    // Field commentService of type CommentService.
    private final CommentService commentService;

    // Constructor of CommentController: Spring (or the caller) passes the dependencies in here.
    CommentController(CommentService commentService) {
        // Stores commentService in the field commentService.
        this.commentService = commentService;
    }

    // GET: all comments of the task, oldest first.
    @GetMapping
    List<Comment> list(@PathVariable long id, Caller caller) {
        // Gives back commentService.commentsOn(id, caller).
        return commentService.commentsOn(id, caller);
    }

    /** 201 without a Location header: comments have no individual resource to point to. */
    // POST: add a comment; answers 201 Created with the new comment as body.
    @PostMapping
    // Fixed HTTP status of the answer: HttpStatus.CREATED.
    @ResponseStatus(HttpStatus.CREATED)
    Comment add(@PathVariable long id, @Valid @RequestBody AddCommentRequest request, Caller caller) {
        // Gives back commentService.add(id, request, caller).
        return commentService.add(id, request, caller);
    }
}
