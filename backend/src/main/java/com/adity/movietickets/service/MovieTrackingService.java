package com.adity.movietickets.service;

import com.adity.movietickets.checker.TicketAvailabilityChecker;
import com.adity.movietickets.checker.TicketAvailabilityResult;
import com.adity.movietickets.dto.MovieTrackingRequest;
import com.adity.movietickets.dto.MovieTrackingResponse;
import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.entity.TrackingCheckLog;
import com.adity.movietickets.entity.User;
import com.adity.movietickets.enums.TicketProvider;
import com.adity.movietickets.enums.TrackingCheckStatus;
import com.adity.movietickets.enums.TrackingStatus;
import com.adity.movietickets.exception.TrackingNotFoundException;
import com.adity.movietickets.repository.MovieTrackingRepository;
import com.adity.movietickets.repository.NotificationLogRepository;
import com.adity.movietickets.repository.TrackingCheckLogRepository;
import com.adity.movietickets.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;

@Service
public class MovieTrackingService {

    private static final Logger log = LoggerFactory.getLogger(MovieTrackingService.class);

    private final MovieTrackingRepository movieTrackingRepository;
    private final TrackingCheckLogRepository trackingCheckLogRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final UserRepository userRepository;
    private final TicketAvailabilityChecker ticketAvailabilityChecker;
    private final TelegramNotificationService telegramNotificationService;
    private final AiTrackingParserService aiTrackingParserService;
    private final int retryIntervalSeconds;
    private final int maxRetries;

    public MovieTrackingService(
            MovieTrackingRepository movieTrackingRepository,
            TrackingCheckLogRepository trackingCheckLogRepository,
            NotificationLogRepository notificationLogRepository,
            UserRepository userRepository,
            TicketAvailabilityChecker ticketAvailabilityChecker,
            TelegramNotificationService telegramNotificationService,
            AiTrackingParserService aiTrackingParserService,
            @Value("${app.scheduler.retry-interval-seconds:30}") int retryIntervalSeconds,
            @Value("${app.scheduler.max-retries:3}") int maxRetries
    ) {
        this.movieTrackingRepository = movieTrackingRepository;
        this.trackingCheckLogRepository = trackingCheckLogRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.userRepository = userRepository;
        this.ticketAvailabilityChecker = ticketAvailabilityChecker;
        this.telegramNotificationService = telegramNotificationService;
        this.aiTrackingParserService = aiTrackingParserService;
        this.retryIntervalSeconds = retryIntervalSeconds;
        this.maxRetries = maxRetries;
    }

    @Transactional
    public MovieTrackingResponse create(MovieTrackingRequest request) {
        MovieTracking tracking = new MovieTracking();
        applyRequest(tracking, request);
        tracking.setStatus(TrackingStatus.ACTIVE);
        tracking.setUser(getCurrentUser());
        return MovieTrackingResponse.from(movieTrackingRepository.save(tracking));
    }

    public MovieTrackingRequest parsePrompt(com.adity.movietickets.dto.AiPromptRequest promptRequest) {
        return aiTrackingParserService.parsePrompt(promptRequest.prompt());
    }

    @Transactional
    public MovieTrackingResponse createFromPrompt(com.adity.movietickets.dto.AiPromptRequest promptRequest) {
        MovieTrackingRequest request = parsePrompt(promptRequest);
        return create(request);
    }

    @Transactional(readOnly = true)
    public List<MovieTrackingResponse> findAll() {
        return movieTrackingRepository.findByUser(getCurrentUser())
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
    public MovieTrackingResponse cancel(Long id) {
        MovieTracking tracking = findEntity(id);
        tracking.setStatus(TrackingStatus.CANCELLED);
        return MovieTrackingResponse.from(movieTrackingRepository.save(tracking));
    }

    @Transactional
    public int checkActiveTrackings() {
        List<MovieTracking> activeTrackings = movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE);
        List<MovieTracking> toCheck = activeTrackings.stream()
                .filter(this::isDueForChecking)
                .toList();
        toCheck.forEach(this::checkTracking);
        return toCheck.size();
    }

    private boolean isDueForChecking(MovieTracking tracking) {
        if (tracking.getLastCheckedAt() == null) {
            return true;
        }

        int interval = tracking.getCheckIntervalSeconds() != null ? tracking.getCheckIntervalSeconds() : 300;

        // If there are consecutive failures but we haven't reached the max retries, retry faster using the retryIntervalSeconds
        if (tracking.getConsecutiveFailures() > 0 && tracking.getConsecutiveFailures() < maxRetries) {
            interval = retryIntervalSeconds;
        }

        return tracking.getLastCheckedAt().plusSeconds(interval).isBefore(LocalDateTime.now());
    }

    private void checkTracking(MovieTracking tracking) {
        LocalDateTime checkedAt = LocalDateTime.now();
        tracking.setLastCheckedAt(checkedAt);

        try {
            TicketAvailabilityResult result = ticketAvailabilityChecker.check(tracking);
            tracking.setLastError(null);
            tracking.setConsecutiveFailures(0);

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

                String notificationMessage = buildTelegramMessage(tracking, result);
                telegramNotificationService.sendNotification(tracking, notificationMessage);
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
            int failures = (tracking.getConsecutiveFailures() != null ? tracking.getConsecutiveFailures() : 0) + 1;
            tracking.setConsecutiveFailures(failures);
            tracking.setLastError(exception.getMessage());

            saveCheckLog(tracking, checkedAt, TrackingCheckStatus.FAILED, null, "Ticket check failed", exception.getMessage());
            log.warn(
                    "Ticket check failed for tracking {} (attempt {}/{}): movie={}, location={}",
                    tracking.getId(),
                    failures,
                    maxRetries,
                    tracking.getMovieName(),
                    tracking.getLocation(),
                    exception
            );

            if (failures >= maxRetries) {
                tracking.setStatus(TrackingStatus.PAUSED);
                log.error("Tracking {} suspended due to {} consecutive failures.", tracking.getId(), failures);

                String warningMessage = String.format(
                        "⚠️ <b>Tracking Suspended</b> ⚠️\n\n" +
                        "Movie tracking for <b>%s</b> at <b>%s</b> has failed repeatedly (%d consecutive failures).\n\n" +
                        "<b>Last Error:</b> %s\n\n" +
                        "Status changed to PAUSED. Please check your scraper configuration or credentials.",
                        tracking.getMovieName(),
                        tracking.getLocation(),
                        failures,
                        exception.getMessage()
                );
                telegramNotificationService.sendNotification(tracking, warningMessage);
            }
        }
        movieTrackingRepository.save(tracking);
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

    private User getCurrentUser() {
        String email = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new org.springframework.security.core.userdetails.UsernameNotFoundException("User not found with email: " + email));
    }

    private MovieTracking findEntity(Long id) {
        MovieTracking tracking = movieTrackingRepository.findById(id)
                .orElseThrow(() -> new TrackingNotFoundException(id));
        User currentUser = getCurrentUser();
        if (tracking.getUser() == null || !tracking.getUser().getId().equals(currentUser.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Access denied to tracking record");
        }
        return tracking;
    }

    private void applyRequest(MovieTracking tracking, MovieTrackingRequest request) {
        tracking.setMovieName(request.movieName());
        tracking.setLocation(request.location());
        tracking.setTicketProvider(request.ticketProvider() == null ? TicketProvider.BOOKMYSHOW : request.ticketProvider());
        tracking.setPreferredTheatre(request.preferredTheatre());
        tracking.setPreferredShowTime(request.preferredShowTime());
        tracking.setPreferredSeats(request.preferredSeats());
        tracking.setCheckIntervalSeconds(request.checkIntervalSeconds() == null ? 300 : request.checkIntervalSeconds());
    }

    private String buildTelegramMessage(MovieTracking tracking, TicketAvailabilityResult result) {
        StringBuilder sb = new StringBuilder();
        
        if (result.matchLevel() == com.adity.movietickets.enums.MatchLevel.EXACT_MATCH) {
            sb.append("🎟️ <b>EXACT MATCH FOUND!</b> 🎟️\n\n");
        } else if (result.matchLevel() == com.adity.movietickets.enums.MatchLevel.THEATRE_FALLBACK) {
            sb.append("⚠️ <b>THEATRE MATCH ONLY (FALLBACK)</b> ⚠️\n\n");
        } else if (result.matchLevel() == com.adity.movietickets.enums.MatchLevel.SHOWTIME_FALLBACK) {
            sb.append("⚠️ <b>SHOWTIME MATCH ONLY (FALLBACK)</b> ⚠️\n\n");
        } else {
            sb.append("⚠️ <b>GENERAL AVAILABILITY ALERT</b> ⚠️\n\n");
        }

        sb.append("<b>Movie:</b> ").append(tracking.getMovieName()).append("\n");
        sb.append("<b>Location:</b> ").append(tracking.getLocation()).append("\n");
        sb.append("<b>Provider:</b> ").append(tracking.getTicketProvider()).append("\n");


        if (tracking.getPreferredTheatre() != null && !tracking.getPreferredTheatre().isBlank()) {
            sb.append("<b>Preferred Theatre:</b> ").append(tracking.getPreferredTheatre()).append("\n");
        }
        if (tracking.getPreferredShowTime() != null && !tracking.getPreferredShowTime().isBlank()) {
            sb.append("<b>Preferred Showtime:</b> ").append(tracking.getPreferredShowTime()).append("\n");
        }
        if (tracking.getPreferredSeats() != null && !tracking.getPreferredSeats().isBlank()) {
            sb.append("<b>Preferred Seats:</b> ").append(tracking.getPreferredSeats()).append("\n");
        }

        sb.append("\n<b>Message:</b> ").append(result.message()).append("\n");

        if (result.bookingUrl() != null && !result.bookingUrl().isBlank()) {
            sb.append("\n<b>Booking Link:</b> <a href=\"").append(result.bookingUrl()).append("\">Book Now</a>\n");
        }
        return sb.toString();
    }
}
