package edu.roomshift.api.controller;

import edu.roomshift.api.dto.Dtos.AnalyticsOverviewView;
import edu.roomshift.api.service.RoomShiftService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {
    private final RoomShiftService service;

    public AnalyticsController(RoomShiftService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    public AnalyticsOverviewView overview() {
        return service.getAnalyticsOverview();
    }
}
