package edu.roomshift.api.controller;

import edu.roomshift.api.security.AuthenticatedUser;
import edu.roomshift.api.service.SseNotificationBroker;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationStreamController {
    private final SseNotificationBroker broker;

    public NotificationStreamController(SseNotificationBroker broker) {
        this.broker = broker;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal AuthenticatedUser user) {
        return broker.subscribe(user.id());
    }
}
