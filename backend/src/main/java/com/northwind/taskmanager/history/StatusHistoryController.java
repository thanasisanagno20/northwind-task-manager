package com.northwind.taskmanager.history;

import com.northwind.taskmanager.security.Caller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Exposes the read-only history of a task.
@RestController
class StatusHistoryController {

    private final StatusHistoryService historyService;

    StatusHistoryController(StatusHistoryService historyService) {
        this.historyService = historyService;
    }

    // GET /api/tasks/42/history
    @GetMapping("/api/tasks/{id}/history")
    List<StatusHistoryEntry> history(@PathVariable long id, Caller caller) {
        return historyService.historyOf(id, caller);
    }
}
