package com.adity.movietickets.dto;

import com.adity.movietickets.entity.NotificationLog;
import com.adity.movietickets.enums.NotificationChannel;
import com.adity.movietickets.enums.NotificationStatus;
import java.time.LocalDateTime;

public record NotificationLogResponse(
        Long id,
        Long trackingId,
        String message,
        NotificationChannel channel,
        LocalDateTime sentAt,
        NotificationStatus status
) {

    public static NotificationLogResponse from(NotificationLog notificationLog) {
        return new NotificationLogResponse(
                notificationLog.getId(),
                notificationLog.getTracking().getId(),
                notificationLog.getMessage(),
                notificationLog.getChannel(),
                notificationLog.getSentAt(),
                notificationLog.getStatus()
        );
    }
}
