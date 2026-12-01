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

    @PostMapping("/rooms")
    public EligibleRoomView createRoom(
        @AuthenticationPrincipal AuthenticatedUser user,
        @jakarta.validation.Valid @RequestBody CreateRoomInput input
    ) {
        return service.createRoom(user.id(), input);
    }

    @GetMapping("/semesters")
    public List<edu.roomshift.api.domain.SemesterEntity> semesters() {
        return service.listSemesters();
    }

    @PostMapping("/semesters")
    public edu.roomshift.api.domain.SemesterEntity createSemester(
        @AuthenticationPrincipal AuthenticatedUser user,
        @jakarta.validation.Valid @RequestBody CreateSemesterInput input
    ) {
        return service.createSemester(user.id(), input);
    }

    @GetMapping("/subjects")
    public List<edu.roomshift.api.domain.SubjectEntity> subjects() {
        return service.listSubjects();
    }

    @PostMapping("/subjects")
    public edu.roomshift.api.domain.SubjectEntity createSubject(
        @AuthenticationPrincipal AuthenticatedUser user,
        @jakarta.validation.Valid @RequestBody CreateSubjectInput input
    ) {
        return service.createSubject(user.id(), input);
    }

    @GetMapping("/maintenance")
    public List<edu.roomshift.api.domain.RoomMaintenanceEntity> maintenance() {
        return service.listMaintenance();
    }

    @PostMapping("/maintenance")
    public edu.roomshift.api.domain.RoomMaintenanceEntity createMaintenance(
        @AuthenticationPrincipal AuthenticatedUser user,
        @jakarta.validation.Valid @RequestBody CreateMaintenanceInput input
    ) {
        return service.createMaintenance(user.id(), input);
    }

    @PostMapping("/import/rooms/preview")
    public CsvRoomImportPreviewResponse previewImport(@jakarta.validation.Valid @RequestBody CsvImportRequest input) {
        return service.previewRoomsCsv(input.csvContent());
    }

    @PostMapping("/import/rooms/commit")
    public CsvRoomImportCommitResponse commitImport(
        @AuthenticationPrincipal AuthenticatedUser user,
        @jakarta.validation.Valid @RequestBody CsvImportRequest input
    ) {
        return service.commitRoomsCsv(user.id(), input.csvContent());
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
