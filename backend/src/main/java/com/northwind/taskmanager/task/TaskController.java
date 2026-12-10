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
@RequestMapping("/api/tasks")
class TaskController {

    private final TaskService taskService;

    TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    // GET /api/tasks?status=...&assigneeId=...  (both filters optional)
    @GetMapping
    List<TaskSummary> list(@RequestParam(required = false) TaskStatus status,
                           @RequestParam(required = false) UUID assigneeId,
                           Caller caller) {
        return taskService.list(new TaskFilter(status, assigneeId), caller);
    }

    // GET /api/tasks/42
    @GetMapping("/{id}")
    TaskDetails get(@PathVariable long id, Caller caller) {
        return taskService.get(id, caller);
    }

    /** The Location is relative so it stays correct behind the nginx proxy without forwarded-header handling. */
    // POST /api/tasks -> 201 Created with a Location header pointing at the new task.
    @PostMapping
    ResponseEntity<TaskDetails> create(@Valid @RequestBody CreateTaskRequest request, Caller caller) {
        TaskDetails created = taskService.create(request, caller);
        return ResponseEntity.created(URI.create("/api/tasks/" + created.id())).body(created);
    }

    // PUT /api/tasks/42: replace all editable fields (the body must contain the current "version").
    @PutMapping("/{id}")
    TaskDetails update(@PathVariable long id, @Valid @RequestBody UpdateTaskRequest request, Caller caller) {
        return taskService.update(id, request, caller);
    }

    // PATCH /api/tasks/42/status: change only the status (the body must contain the current "version").
    @PatchMapping("/{id}/status")
    TaskDetails changeStatus(@PathVariable long id, @Valid @RequestBody ChangeStatusRequest request, Caller caller) {
        return taskService.changeStatus(id, request, caller);
    }

    // DELETE /api/tasks/42 -> 204 No Content (success, empty body).
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id, Caller caller) {
        taskService.delete(id, caller);
    }
}
