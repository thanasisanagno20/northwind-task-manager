// Package of this file: com.northwind.taskmanager.user.
package com.northwind.taskmanager.user;

// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Maps an HTTP GET request to a method.
import org.springframework.web.bind.annotation.GetMapping;
// Sets a common URL prefix for all methods of the class.
import org.springframework.web.bind.annotation.RequestMapping;
// Marks a controller whose return values are written as JSON in the response body.
import org.springframework.web.bind.annotation.RestController;

// JDK: ordered collection.
import java.util.List;

// All endpoints here live under /api.
@RestController
// Base URL path of every method in this controller: "/api".
@RequestMapping("/api")
// Declares the class UserController.
class UserController {

    // Source of the list of users a task may be assigned to.
    private final AssigneeDirectory assigneeDirectory;

    // Constructor of UserController: Spring (or the caller) passes the dependencies in here.
    UserController(AssigneeDirectory assigneeDirectory) {
        // Stores assigneeDirectory in the field assigneeDirectory.
        this.assigneeDirectory = assigneeDirectory;
    }

    /** The caller as described by the token; the row in {@code app_user} was already refreshed by the filter. */
    // GET /api/me ("Caller caller" is filled in by CallerArgumentResolver from the token).
    @GetMapping("/me")
    CurrentUser me(Caller caller) {
        // Gives back CurrentUser.from(caller).
        return CurrentUser.from(caller);
    }

    // GET /api/users/assignees: only assigners may call it (enforced in SecurityConfig).
    @GetMapping("/users/assignees")
    List<UserRef> assignees(Caller caller) {
        // Gives back assigneeDirectory.assigneesFor(caller).
        return assigneeDirectory.assigneesFor(caller);
    }
}
