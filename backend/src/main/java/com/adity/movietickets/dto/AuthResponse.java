package com.adity.movietickets.dto;

public record AuthResponse(
        String token,
        String email,
        String name
) {}
