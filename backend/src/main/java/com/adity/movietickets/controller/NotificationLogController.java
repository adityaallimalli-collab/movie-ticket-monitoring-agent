package com.adity.movietickets.controller;

import com.adity.movietickets.dto.NotificationLogResponse;
import com.adity.movietickets.service.NotificationLogService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NotificationLogController {

    private final NotificationLogService notificationLogService;

    public NotificationLogController(NotificationLogService notificationLogService) {
        this.notificationLogService = notificationLogService;
    }

    @GetMapping("/api/notifications")
    List<NotificationLogResponse> findAll() {
        return notificationLogService.findAll();
    }

    @GetMapping("/api/trackings/{trackingId}/notifications")
    List<NotificationLogResponse> findByTrackingId(@PathVariable Long trackingId) {
        return notificationLogService.findByTrackingId(trackingId);
    }
}
