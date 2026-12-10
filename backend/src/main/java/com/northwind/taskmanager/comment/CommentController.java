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
