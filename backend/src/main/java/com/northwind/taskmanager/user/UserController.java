package com.northwind.taskmanager.user;

import com.northwind.taskmanager.security.Caller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
class UserController {

    private final AssigneeDirectory assigneeDirectory;

    UserController(AssigneeDirectory assigneeDirectory) {
        this.assigneeDirectory = assigneeDirectory;
    }

    /** The caller as described by the token; the row in {@code app_user} was already refreshed by the filter. */
    @GetMapping("/me")
    CurrentUser me(Caller caller) {
        return CurrentUser.from(caller);
    }

    @GetMapping("/users/assignees")
    List<UserRef> assignees(Caller caller) {
        return assigneeDirectory.assigneesFor(caller);
    }
}
