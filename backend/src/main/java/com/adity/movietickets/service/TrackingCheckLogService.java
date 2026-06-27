package com.adity.movietickets.service;

import com.adity.movietickets.dto.TrackingCheckLogResponse;
import com.adity.movietickets.exception.TrackingNotFoundException;
import com.adity.movietickets.repository.MovieTrackingRepository;
import com.adity.movietickets.repository.TrackingCheckLogRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrackingCheckLogService {

    private final TrackingCheckLogRepository trackingCheckLogRepository;
    private final MovieTrackingRepository movieTrackingRepository;

    public TrackingCheckLogService(
            TrackingCheckLogRepository trackingCheckLogRepository,
            MovieTrackingRepository movieTrackingRepository
    ) {
        this.trackingCheckLogRepository = trackingCheckLogRepository;
        this.movieTrackingRepository = movieTrackingRepository;
    }

    @Transactional(readOnly = true)
    public List<TrackingCheckLogResponse> findAll() {
        return trackingCheckLogRepository.findAll()
                .stream()
                .map(TrackingCheckLogResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TrackingCheckLogResponse> findByTrackingId(Long trackingId) {
        if (!movieTrackingRepository.existsById(trackingId)) {
            throw new TrackingNotFoundException(trackingId);
        }

        return trackingCheckLogRepository.findByTrackingIdOrderByCheckedAtDesc(trackingId)
                .stream()
                .map(TrackingCheckLogResponse::from)
                .toList();
    }
}
