package com.adity.movietickets.dto;

import jakarta.validation.constraints.NotBlank;

public record MovieTrackingRequest(
        @NotBlank String movieName,
        @NotBlank String location,
        String preferredTheatre,
        String preferredShowTime,
        String preferredSeats
) {
}
