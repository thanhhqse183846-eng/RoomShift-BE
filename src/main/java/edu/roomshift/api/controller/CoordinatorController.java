package edu.roomshift.api.controller;

import edu.roomshift.api.domain.RequestStatus;
import edu.roomshift.api.domain.Role;
import edu.roomshift.api.domain.CampusEntity;
import edu.roomshift.api.dto.Dtos.*;
import edu.roomshift.api.security.AuthenticatedUser;
import edu.roomshift.api.service.RoomShiftService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/coordinator")
public class CoordinatorController {
    private final RoomShiftService service;

    public CoordinatorController(RoomShiftService service) {
        this.service = service;
    }

    @GetMapping("/requests")
    public List<ChangeRequestView> list(
        @RequestParam(required = false) String date,
        @RequestParam(required = false) String campusId,
        @RequestParam(required = false) RequestStatus status
    ) {
        return service.listCoordinatorRequests(date, campusId, status);
    }

    @GetMapping("/campuses")
    public List<CampusEntity> campuses() {
        return service.listCampuses();
    }

    @GetMapping("/requests/{id}")
    public ChangeRequestView detail(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return service.getRequestDetail(id, user.id(), Role.COORDINATOR);
    }

    @GetMapping("/requests/{id}/eligible-rooms")
    public List<EligibleRoomView> eligibleRooms(@PathVariable String id) {
        return service.findEligibleRooms(id);
    }

    @PostMapping("/requests/{id}/claim")
    public ChangeRequestView claim(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return service.claimRequest(user.id(), id);
    }

    @PostMapping("/requests/{id}/release")
    public ChangeRequestView release(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return service.releaseRequest(user.id(), id);
    }

    @PostMapping("/requests/{id}/approve")
    public ChangeRequestView approve(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable String id,
        @Valid @RequestBody ApproveRequestInput input
    ) {
        return service.approveChangeRequest(user.id(), id, input.targetRoomId());
    }

    @PostMapping("/requests/{id}/revision")
    public ChangeRequestView requestRevision(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable String id,
        @Valid @RequestBody RevisionRequestInput input
    ) {
        return service.requestRevision(user.id(), id, input.comment());
    }
}
