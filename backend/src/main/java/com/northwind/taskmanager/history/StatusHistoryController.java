package com.northwind.taskmanager.history;

// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Spring MVC: handles HTTP GET.
import org.springframework.web.bind.annotation.GetMapping;
// Spring MVC: value taken from the URL path.
import org.springframework.web.bind.annotation.PathVariable;
// Spring MVC: controller that returns JSON.
import org.springframework.web.bind.annotation.RestController;

// JDK: ordered collection.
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
