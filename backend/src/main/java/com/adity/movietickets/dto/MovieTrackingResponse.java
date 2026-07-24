package com.adity.movietickets.dto;

import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.enums.TicketProvider;
import com.adity.movietickets.enums.TrackingStatus;
import java.time.LocalDateTime;

public record MovieTrackingResponse(
        Long id,
        String movieName,
        String location,
        TicketProvider ticketProvider,
        String preferredTheatre,
        String preferredShowTime,
        String preferredSeats,
        TrackingStatus status,
        String bookingUrl,
        LocalDateTime lastCheckedAt,
        String lastError,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Integer checkIntervalSeconds,
        Integer consecutiveFailures
) {

    public static MovieTrackingResponse from(MovieTracking tracking) {
        return new MovieTrackingResponse(
                tracking.getId(),
                tracking.getMovieName(),
                tracking.getLocation(),
                tracking.getTicketProvider(),
                tracking.getPreferredTheatre(),
                tracking.getPreferredShowTime(),
                tracking.getPreferredSeats(),
                tracking.getStatus(),
                tracking.getBookingUrl(),
                tracking.getLastCheckedAt(),
                tracking.getLastError(),
                tracking.getCreatedAt(),
                tracking.getUpdatedAt(),
                tracking.getCheckIntervalSeconds(),
                tracking.getConsecutiveFailures()
        );
    }
}
