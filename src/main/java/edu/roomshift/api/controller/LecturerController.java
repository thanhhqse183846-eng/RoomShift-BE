package edu.roomshift.api.controller;

import edu.roomshift.api.domain.Role;
import edu.roomshift.api.domain.RequestStatus;
import edu.roomshift.api.dto.Dtos.*;
import edu.roomshift.api.security.AuthenticatedUser;
import edu.roomshift.api.service.RoomShiftService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/lecturer")
public class LecturerController {
    private final RoomShiftService service;

    public LecturerController(RoomShiftService service) {
        this.service = service;
    }

    @GetMapping("/sessions")
    public List<SessionView> sessions(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.getLecturerSessions(user.id());
    }

    @GetMapping("/requests")
    public List<ChangeRequestView> requests(@AuthenticationPrincipal AuthenticatedUser user,
        @RequestParam(required = false) RequestStatus status) {
        return service.getLecturerRequests(user.id(), status);
    }

    @GetMapping("/requests/{id}")
    public ChangeRequestView detail(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return service.getRequestDetail(id, user.id(), Role.LECTURER);
    }

    @PostMapping("/requests/{id}/withdraw")
    public ChangeRequestView withdraw(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return service.withdrawRequest(user.id(), id);
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public ChangeRequestView create(
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody CreateChangeRequestInput input
    ) {
        return service.createChangeRequest(user.id(), input);
    }

    @PatchMapping("/requests/{id}")
    public ChangeRequestView resubmit(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable String id,
        @Valid @RequestBody ResubmitChangeRequestInput input
    ) {
        return service.resubmitChangeRequest(user.id(), id, input);
    }
}
