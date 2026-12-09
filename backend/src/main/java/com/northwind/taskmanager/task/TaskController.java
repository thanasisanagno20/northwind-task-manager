package com.northwind.taskmanager.task;

import com.northwind.taskmanager.security.Caller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
}
