// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Triggers validation of the request body (the annotations on CreateTaskRequest etc.).
import jakarta.validation.Valid;
// Spring: HTTP status codes.
import org.springframework.http.HttpStatus;
// Lets us choose the status code and headers of a response ourselves.
import org.springframework.http.ResponseEntity;
// One annotation per HTTP verb: they connect a method to "VERB + path".
import org.springframework.web.bind.annotation.DeleteMapping;
// Spring MVC: handles HTTP GET.
import org.springframework.web.bind.annotation.GetMapping;
// Spring MVC: handles HTTP PATCH.
import org.springframework.web.bind.annotation.PatchMapping;
// Takes a value from the URL path, e.g. the 42 in /api/tasks/42.
import org.springframework.web.bind.annotation.PathVariable;
// Spring MVC: handles HTTP POST.
import org.springframework.web.bind.annotation.PostMapping;
// Spring MVC: handles HTTP PUT.
import org.springframework.web.bind.annotation.PutMapping;
// Reads the JSON request body and converts it into a Java object.
import org.springframework.web.bind.annotation.RequestBody;
// Spring MVC: base path of a controller.
import org.springframework.web.bind.annotation.RequestMapping;
// Takes a value from the query string, e.g. ?status=TODO.
import org.springframework.web.bind.annotation.RequestParam;
// Sets the HTTP status of a method that returns nothing.
import org.springframework.web.bind.annotation.ResponseStatus;
// Spring MVC: controller that returns JSON.
import org.springframework.web.bind.annotation.RestController;

// JDK: a web address.
import java.net.URI;
// JDK: ordered collection.
import java.util.List;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

// REST controller for tasks: thin on purpose, it only translates HTTP to service calls and back.
@RestController
// Base URL path of every method in this controller: "/api/tasks".
@RequestMapping("/api/tasks")
// Declares the class TaskController.
class TaskController {

    // Field taskService of type TaskService.
    private final TaskService taskService;

    // Constructor of TaskController: Spring (or the caller) passes the dependencies in here.
    TaskController(TaskService taskService) {
        // Stores taskService in the field taskService.
        this.taskService = taskService;
    }

    // GET /api/tasks?status=...&assigneeId=...  (both filters optional)
    @GetMapping
    // Query parameters status and assigneeId are optional filters.
    List<TaskSummary> list(@RequestParam(required = false) TaskStatus status,
                           @RequestParam(required = false) UUID assigneeId,
                           // Caller is built from the token by the argument resolver.
                           Caller caller) {
        // Gives back taskService.list(new TaskFilter(status, assigneeId), caller).
        return taskService.list(new TaskFilter(status, assigneeId), caller);
    }

    // GET /api/tasks/42
    @GetMapping("/{id}")
    TaskDetails get(@PathVariable long id, Caller caller) {
        // Gives back taskService.get(id, caller).
        return taskService.get(id, caller);
    }

    /** The Location is relative so it stays correct behind the nginx proxy without forwarded-header handling. */
    // POST /api/tasks -> 201 Created with a Location header pointing at the new task.
    @PostMapping
    ResponseEntity<TaskDetails> create(@Valid @RequestBody CreateTaskRequest request, Caller caller) {
        // Local value created: taskService.create(request, caller).
        TaskDetails created = taskService.create(request, caller);
        // Gives back ResponseEntity.created(URI.create("/api/tasks/" + created.i....
        return ResponseEntity.created(URI.create("/api/tasks/" + created.id())).body(created);
    }

    // PUT /api/tasks/42: replace all editable fields (the body must contain the current "version").
    @PutMapping("/{id}")
    TaskDetails update(@PathVariable long id, @Valid @RequestBody UpdateTaskRequest request, Caller caller) {
        // Gives back taskService.update(id, request, caller).
        return taskService.update(id, request, caller);
    }

    // PATCH /api/tasks/42/status: change only the status (the body must contain the current "version").
    @PatchMapping("/{id}/status")
    TaskDetails changeStatus(@PathVariable long id, @Valid @RequestBody ChangeStatusRequest request, Caller caller) {
        // Gives back taskService.changeStatus(id, request, caller).
        return taskService.changeStatus(id, request, caller);
    }

    // DELETE /api/tasks/42 -> 204 No Content (success, empty body).
    @DeleteMapping("/{id}")
    // Fixed HTTP status of the answer: HttpStatus.NO_CONTENT.
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id, Caller caller) {
        // Delete through the service, which checks the role first.
        taskService.delete(id, caller);
    }
}
