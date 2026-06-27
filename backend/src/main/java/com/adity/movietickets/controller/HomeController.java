package com.adity.movietickets.controller;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

    @GetMapping("/")
    Map<String, Object> home() {
        return Map.of(
                "name", "Movie Ticket Monitoring Agent",
                "status", "running",
                "endpoints", List.of(
                        "GET /api/trackings",
                        "POST /api/trackings",
                        "GET /api/checks",
                        "GET /api/trackings/{id}/checks",
                        "GET /api/notifications"
                )
        );
    }
}
