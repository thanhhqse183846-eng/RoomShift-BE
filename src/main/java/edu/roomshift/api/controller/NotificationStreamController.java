package edu.roomshift.api.controller;

import edu.roomshift.api.security.AuthenticatedUser;
import edu.roomshift.api.service.SseNotificationBroker;
import edu.roomshift.api.service.RoomShiftService;
import edu.roomshift.api.dto.Dtos.NotificationView;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationStreamController {
    private final SseNotificationBroker broker;
    private final RoomShiftService service;

    public NotificationStreamController(SseNotificationBroker broker, RoomShiftService service) {
        this.broker = broker;
        this.service = service;
    }

    @GetMapping
    public List<NotificationView> notifications(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.getStudentNotifications(user.id());
    }

    @PostMapping("/{id}/read")
    public NotificationView read(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return service.markNotificationRead(user.id(), id);
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal AuthenticatedUser user) {
        return broker.subscribe(user.id());
    }
}
