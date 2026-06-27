package com.adity.movietickets.controller;

import com.adity.movietickets.dto.TrackingCheckLogResponse;
import com.adity.movietickets.service.TrackingCheckLogService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TrackingCheckLogController {

    private final TrackingCheckLogService trackingCheckLogService;

    public TrackingCheckLogController(TrackingCheckLogService trackingCheckLogService) {
        this.trackingCheckLogService = trackingCheckLogService;
    }

    @GetMapping("/api/checks")
    List<TrackingCheckLogResponse> findAll() {
        return trackingCheckLogService.findAll();
    }

    @GetMapping("/api/trackings/{trackingId}/checks")
    List<TrackingCheckLogResponse> findByTrackingId(@PathVariable Long trackingId) {
        return trackingCheckLogService.findByTrackingId(trackingId);
    }
}
