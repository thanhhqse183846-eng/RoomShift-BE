package edu.roomshift.api.controller;

import edu.roomshift.api.domain.CampusEntity;
import edu.roomshift.api.dto.Dtos.*;
import edu.roomshift.api.security.AuthenticatedUser;
import edu.roomshift.api.service.RoomShiftService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final RoomShiftService service;

    public AuthController(RoomShiftService service) {
        this.service = service;
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest input) {
        return service.login(input);
    }

    @PostMapping("/auth/refresh")
    public LoginResponse refresh(@Valid @RequestBody RefreshRequest input) {
        return service.refresh(input);
    }

    @PostMapping("/auth/logout")
    public void logout(@AuthenticationPrincipal AuthenticatedUser user) {
        service.logout(user.id());
    }

    @GetMapping("/auth/me")
    public UserDto me(@AuthenticationPrincipal AuthenticatedUser user) {
        return new UserDto(user.id(), user.name(), user.email(), user.role());
    }

    @GetMapping("/campuses")
    public List<CampusEntity> campuses() {
        return service.listCampuses();
    }
}
