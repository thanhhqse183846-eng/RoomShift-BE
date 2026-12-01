package edu.roomshift.api.controller;

import edu.roomshift.api.dto.Dtos.*;
import edu.roomshift.api.security.AuthenticatedUser;
import edu.roomshift.api.service.RoomShiftService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/student")
public class StudentController {
    private final RoomShiftService service;

    public StudentController(RoomShiftService service) {
        this.service = service;
    }

    @GetMapping("/sessions")
    public List<SessionView> sessions(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.getStudentSessions(user.id());
    }

    @GetMapping("/sessions/{id}")
    public StudentSessionDetailView sessionDetail(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return service.getStudentSessionDetail(user.id(), id);
    }

    @GetMapping("/notifications")
    public List<NotificationView> notifications(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.getStudentNotifications(user.id());
    }

    @PatchMapping("/notifications/{id}/read")
    public NotificationView markRead(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return service.markNotificationRead(user.id(), id);
    }
}
