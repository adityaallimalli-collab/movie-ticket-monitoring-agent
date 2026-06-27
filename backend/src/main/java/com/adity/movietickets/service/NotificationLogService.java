package com.adity.movietickets.service;

import com.adity.movietickets.dto.NotificationLogResponse;
import com.adity.movietickets.exception.TrackingNotFoundException;
import com.adity.movietickets.repository.MovieTrackingRepository;
import com.adity.movietickets.repository.NotificationLogRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationLogService {

    private final NotificationLogRepository notificationLogRepository;
    private final MovieTrackingRepository movieTrackingRepository;

    public NotificationLogService(
            NotificationLogRepository notificationLogRepository,
            MovieTrackingRepository movieTrackingRepository
    ) {
        this.notificationLogRepository = notificationLogRepository;
        this.movieTrackingRepository = movieTrackingRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationLogResponse> findAll() {
        return notificationLogRepository.findAll()
                .stream()
                .map(NotificationLogResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationLogResponse> findByTrackingId(Long trackingId) {
        if (!movieTrackingRepository.existsById(trackingId)) {
            throw new TrackingNotFoundException(trackingId);
        }

        return notificationLogRepository.findByTrackingIdOrderBySentAtDesc(trackingId)
                .stream()
                .map(NotificationLogResponse::from)
                .toList();
    }
}
