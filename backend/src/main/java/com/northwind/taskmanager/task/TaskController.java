package com.northwind.taskmanager.task;

import com.northwind.taskmanager.security.Caller;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tasks")
class TaskController {

    private final TaskService taskService;

    TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    List<TaskSummary> list(@RequestParam(required = false) TaskStatus status,
                           @RequestParam(required = false) UUID assigneeId,
                           Caller caller) {
        return taskService.list(new TaskFilter(status, assigneeId), caller);
    }

    @GetMapping("/{id}")
    TaskDetails get(@PathVariable long id, Caller caller) {
        return taskService.get(id, caller);
    }

    /** The Location is relative so it stays correct behind the nginx proxy without forwarded-header handling. */
    @PostMapping
    ResponseEntity<TaskDetails> create(@Valid @RequestBody CreateTaskRequest request, Caller caller) {
        TaskDetails created = taskService.create(request, caller);
        return ResponseEntity.created(URI.create("/api/tasks/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    TaskDetails update(@PathVariable long id, @Valid @RequestBody UpdateTaskRequest request, Caller caller) {
        return taskService.update(id, request, caller);
    }

    @PatchMapping("/{id}/status")
    TaskDetails changeStatus(@PathVariable long id, @Valid @RequestBody ChangeStatusRequest request, Caller caller) {
        return taskService.changeStatus(id, request, caller);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id, Caller caller) {
        taskService.delete(id, caller);
    }
}
