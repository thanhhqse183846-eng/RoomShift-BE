package edu.roomshift.api.controller;

import edu.roomshift.api.domain.AuditLogEntity;
import edu.roomshift.api.dto.Dtos.*;
import edu.roomshift.api.security.AuthenticatedUser;
import edu.roomshift.api.service.OutboxProcessorService;
import edu.roomshift.api.service.RoomShiftService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {
    private final RoomShiftService service;
    private final OutboxProcessorService outboxProcessor;

    public AdminController(RoomShiftService service, OutboxProcessorService outboxProcessor) {
        this.service = service;
        this.outboxProcessor = outboxProcessor;
    }

    @GetMapping("/overview")
    public AdminOverviewView overview() {
        return service.getAdminOverview();
    }

    @GetMapping("/rooms")
    public List<EligibleRoomView> rooms() {
        return service.listAllRooms();
    }

    @PatchMapping("/rooms/{id}/status")
    public EligibleRoomView toggleRoom(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable String id,
        @RequestBody ToggleRoomStatusInput input
    ) {
        return service.toggleRoomStatus(user.id(), id, input.active());
    }

    @GetMapping("/audit-logs")
    public List<AuditLogEntity> auditLogs() {
        return service.listAuditLogs();
    }

    @PostMapping("/outbox/retry")
    public Map<String, Integer> retryOutbox() {
        int processed = outboxProcessor.processPendingOutbox(false);
        return Map.of("processed", processed);
    }
}
