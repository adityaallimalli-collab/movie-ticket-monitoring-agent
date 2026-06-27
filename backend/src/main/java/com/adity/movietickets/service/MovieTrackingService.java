package com.adity.movietickets.service;

import com.adity.movietickets.checker.TicketAvailabilityChecker;
import com.adity.movietickets.checker.TicketAvailabilityResult;
import com.adity.movietickets.dto.MovieTrackingRequest;
import com.adity.movietickets.dto.MovieTrackingResponse;
import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.entity.TrackingCheckLog;
import com.adity.movietickets.enums.TicketProvider;
import com.adity.movietickets.enums.TrackingCheckStatus;
import com.adity.movietickets.enums.TrackingStatus;
import com.adity.movietickets.exception.TrackingNotFoundException;
import com.adity.movietickets.repository.MovieTrackingRepository;
import com.adity.movietickets.repository.NotificationLogRepository;
import com.adity.movietickets.repository.TrackingCheckLogRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MovieTrackingService {

    private static final Logger log = LoggerFactory.getLogger(MovieTrackingService.class);

    private final MovieTrackingRepository movieTrackingRepository;
    private final TrackingCheckLogRepository trackingCheckLogRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final TicketAvailabilityChecker ticketAvailabilityChecker;

    public MovieTrackingService(
            MovieTrackingRepository movieTrackingRepository,
            TrackingCheckLogRepository trackingCheckLogRepository,
            NotificationLogRepository notificationLogRepository,
            TicketAvailabilityChecker ticketAvailabilityChecker
    ) {
        this.movieTrackingRepository = movieTrackingRepository;
        this.trackingCheckLogRepository = trackingCheckLogRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.ticketAvailabilityChecker = ticketAvailabilityChecker;
    }

    @Transactional
    public MovieTrackingResponse create(MovieTrackingRequest request) {
        MovieTracking tracking = new MovieTracking();
        applyRequest(tracking, request);
        tracking.setStatus(TrackingStatus.ACTIVE);
        return MovieTrackingResponse.from(movieTrackingRepository.save(tracking));
    }

    @Transactional(readOnly = true)
    public List<MovieTrackingResponse> findAll() {
        return movieTrackingRepository.findAll()
                .stream()
                .map(MovieTrackingResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public MovieTrackingResponse findById(Long id) {
        return MovieTrackingResponse.from(findEntity(id));
    }

    @Transactional
    public MovieTrackingResponse update(Long id, MovieTrackingRequest request) {
        MovieTracking tracking = findEntity(id);
        applyRequest(tracking, request);
        return MovieTrackingResponse.from(tracking);
    }

    @Transactional
    public MovieTrackingResponse pause(Long id) {
        MovieTracking tracking = findEntity(id);
        tracking.setStatus(TrackingStatus.PAUSED);
        return MovieTrackingResponse.from(tracking);
    }

    @Transactional
    public MovieTrackingResponse resume(Long id) {
        MovieTracking tracking = findEntity(id);
        tracking.setStatus(TrackingStatus.ACTIVE);
        tracking.setLastError(null);
        return MovieTrackingResponse.from(tracking);
    }

    @Transactional
    public void delete(Long id) {
        MovieTracking tracking = findEntity(id);
        tracking.setStatus(TrackingStatus.CANCELLED);
        trackingCheckLogRepository.deleteByTrackingId(id);
        notificationLogRepository.deleteByTrackingId(id);
        movieTrackingRepository.delete(tracking);
    }

    @Transactional
    public int checkActiveTrackings() {
        List<MovieTracking> activeTrackings = movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE);
        activeTrackings.forEach(this::checkTracking);
        return activeTrackings.size();
    }

    private void checkTracking(MovieTracking tracking) {
        LocalDateTime checkedAt = LocalDateTime.now();
        tracking.setLastCheckedAt(checkedAt);

        try {
            TicketAvailabilityResult result = ticketAvailabilityChecker.check(tracking);
            tracking.setLastError(null);

            if (result.available()) {
                tracking.setStatus(TrackingStatus.FOUND);
                tracking.setBookingUrl(result.bookingUrl());
                saveCheckLog(tracking, checkedAt, TrackingCheckStatus.AVAILABLE, result.bookingUrl(), result.message(), null);
                log.info(
                        "Tickets found for tracking {}: movie={}, location={}, message={}",
                        tracking.getId(),
                        tracking.getMovieName(),
                        tracking.getLocation(),
                        result.message()
                );
                return;
            }

            saveCheckLog(tracking, checkedAt, TrackingCheckStatus.UNAVAILABLE, null, result.message(), null);
            log.info(
                    "Tickets unavailable for tracking {}: movie={}, location={}, message={}",
                    tracking.getId(),
                    tracking.getMovieName(),
                    tracking.getLocation(),
                    result.message()
            );
        } catch (RuntimeException exception) {
            tracking.setLastError(exception.getMessage());
            saveCheckLog(tracking, checkedAt, TrackingCheckStatus.FAILED, null, "Ticket check failed", exception.getMessage());
            log.warn(
                    "Ticket check failed for tracking {}: movie={}, location={}",
                    tracking.getId(),
                    tracking.getMovieName(),
                    tracking.getLocation(),
                    exception
            );
        }
    }

    private void saveCheckLog(
            MovieTracking tracking,
            LocalDateTime checkedAt,
            TrackingCheckStatus status,
            String bookingUrl,
            String message,
            String errorMessage
    ) {
        TrackingCheckLog checkLog = new TrackingCheckLog();
        checkLog.setTracking(tracking);
        checkLog.setCheckedAt(checkedAt);
        checkLog.setStatus(status);
        checkLog.setBookingUrl(bookingUrl);
        checkLog.setMessage(message);
        checkLog.setErrorMessage(errorMessage);
        trackingCheckLogRepository.save(checkLog);
    }

    private MovieTracking findEntity(Long id) {
        return movieTrackingRepository.findById(id)
                .orElseThrow(() -> new TrackingNotFoundException(id));
    }

    private void applyRequest(MovieTracking tracking, MovieTrackingRequest request) {
        tracking.setMovieName(request.movieName());
        tracking.setLocation(request.location());
        tracking.setTicketProvider(request.ticketProvider() == null ? TicketProvider.BOOKMYSHOW : request.ticketProvider());
        tracking.setPreferredTheatre(request.preferredTheatre());
        tracking.setPreferredShowTime(request.preferredShowTime());
        tracking.setPreferredSeats(request.preferredSeats());
    }
}



