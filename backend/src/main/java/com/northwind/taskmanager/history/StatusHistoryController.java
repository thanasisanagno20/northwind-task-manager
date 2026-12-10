// Package of this file: com.northwind.taskmanager.history.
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
// Declares the class StatusHistoryController.
class StatusHistoryController {

    // Field historyService of type StatusHistoryService.
    private final StatusHistoryService historyService;

    // Constructor of StatusHistoryController: Spring (or the caller) passes the dependencies in here.
    StatusHistoryController(StatusHistoryService historyService) {
        // Stores historyService in the field historyService.
        this.historyService = historyService;
    }

    // GET /api/tasks/42/history
    @GetMapping("/api/tasks/{id}/history")
    List<StatusHistoryEntry> history(@PathVariable long id, Caller caller) {
        // Gives back historyService.historyOf(id, caller).
        return historyService.historyOf(id, caller);
    }
}
