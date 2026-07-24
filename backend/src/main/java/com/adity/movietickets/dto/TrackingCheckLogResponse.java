package com.adity.movietickets.dto;

import com.adity.movietickets.entity.TrackingCheckLog;
import com.adity.movietickets.enums.TrackingCheckStatus;
import java.time.LocalDateTime;

public record TrackingCheckLogResponse(
        Long id,
        Long trackingId,
        String movieName,
        LocalDateTime checkedAt,
        TrackingCheckStatus status,
        String bookingUrl,
        String message,
        String errorMessage
) {

    public static TrackingCheckLogResponse from(TrackingCheckLog checkLog) {
        return new TrackingCheckLogResponse(
                checkLog.getId(),
                checkLog.getTracking().getId(),
                checkLog.getTracking().getMovieName(),
                checkLog.getCheckedAt(),
                checkLog.getStatus(),
                checkLog.getBookingUrl(),
                checkLog.getMessage(),
                checkLog.getErrorMessage()
        );
    }
}
