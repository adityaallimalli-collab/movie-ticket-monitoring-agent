package com.adity.movietickets.dto;

import com.adity.movietickets.enums.TicketProvider;
import jakarta.validation.constraints.NotBlank;

public record MovieTrackingRequest(
        @NotBlank String movieName,
        @NotBlank String location,
        TicketProvider ticketProvider,
        String preferredTheatre,
        String preferredShowTime,
        String preferredSeats
) {
}
