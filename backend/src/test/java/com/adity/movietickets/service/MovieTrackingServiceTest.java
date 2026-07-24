package com.adity.movietickets.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.adity.movietickets.checker.TicketAvailabilityChecker;
import com.adity.movietickets.checker.TicketAvailabilityResult;
import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.enums.TicketProvider;
import com.adity.movietickets.enums.TrackingStatus;
import com.adity.movietickets.repository.MovieTrackingRepository;
import com.adity.movietickets.repository.NotificationLogRepository;
import com.adity.movietickets.repository.TrackingCheckLogRepository;
import com.adity.movietickets.repository.UserRepository;
import com.adity.movietickets.dto.MovieTrackingResponse;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MovieTrackingServiceTest {

    @Mock
    private MovieTrackingRepository movieTrackingRepository;

    @Mock
    private TrackingCheckLogRepository trackingCheckLogRepository;

    @Mock
    private NotificationLogRepository notificationLogRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TicketAvailabilityChecker ticketAvailabilityChecker;

    @Mock
    private TelegramNotificationService telegramNotificationService;

    @Mock
    private AiTrackingParserService aiTrackingParserService;

    private MovieTrackingService movieTrackingService;

    private MovieTracking tracking;

    @BeforeEach
    void setUp() {
        movieTrackingService = new MovieTrackingService(
                movieTrackingRepository,
                trackingCheckLogRepository,
                notificationLogRepository,
                userRepository,
                ticketAvailabilityChecker,
                telegramNotificationService,
                aiTrackingParserService,
                30,
                3
        );
        tracking = new MovieTracking();
        tracking.setMovieName("Pushpa 2");
        tracking.setLocation("Vijayawada");
        tracking.setTicketProvider(TicketProvider.BOOKMYSHOW);
        tracking.setStatus(TrackingStatus.ACTIVE);
    }

    @Test
    void checkActiveTrackings_WhenAvailable_UpdatesStatusAndSendsTelegramNotification() {
        when(movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE)).thenReturn(List.of(tracking));
        when(ticketAvailabilityChecker.check(tracking))
                .thenReturn(TicketAvailabilityResult.available("https://bms.com/pushpa2", "Pushpa 2 is open"));

        int checkedCount = movieTrackingService.checkActiveTrackings();

        assertEquals(1, checkedCount);
        assertEquals(TrackingStatus.FOUND, tracking.getStatus());
        assertEquals("https://bms.com/pushpa2", tracking.getBookingUrl());

        verify(trackingCheckLogRepository).save(any());
        verify(telegramNotificationService).sendNotification(eq(tracking), contains("Pushpa 2"));
    }

    @Test
    void checkActiveTrackings_WhenUnavailable_DoesNotSendTelegramNotification() {
        when(movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE)).thenReturn(List.of(tracking));
        when(ticketAvailabilityChecker.check(tracking))
                .thenReturn(TicketAvailabilityResult.unavailable("Pushpa 2 is not yet open"));

        int checkedCount = movieTrackingService.checkActiveTrackings();

        assertEquals(1, checkedCount);
        assertEquals(TrackingStatus.ACTIVE, tracking.getStatus());

        verify(trackingCheckLogRepository).save(any());
        verify(telegramNotificationService, never()).sendNotification(any(), any());
    }

    @Test
    void checkActiveTrackings_FiltersBasedOnInterval() {
        // Record 1: Checked 10 seconds ago (interval = 300s) -> Should NOT check
        MovieTracking rec1 = new MovieTracking();
        rec1.setStatus(TrackingStatus.ACTIVE);
        rec1.setCheckIntervalSeconds(300);
        rec1.setLastCheckedAt(LocalDateTime.now().minusSeconds(10));

        // Record 2: Checked 6 minutes ago (interval = 300s) -> Should check
        MovieTracking rec2 = new MovieTracking();
        rec2.setStatus(TrackingStatus.ACTIVE);
        rec2.setCheckIntervalSeconds(300);
        rec2.setLastCheckedAt(LocalDateTime.now().minusSeconds(360));

        // Record 3: Checked 40 seconds ago, had transient failure (consecutiveFailures=1, retryInterval=30s) -> Should check
        MovieTracking rec3 = new MovieTracking();
        rec3.setStatus(TrackingStatus.ACTIVE);
        rec3.setCheckIntervalSeconds(300);
        rec3.setConsecutiveFailures(1);
        rec3.setLastCheckedAt(LocalDateTime.now().minusSeconds(40));

        when(movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE)).thenReturn(List.of(rec1, rec2, rec3));
        when(ticketAvailabilityChecker.check(any())).thenReturn(TicketAvailabilityResult.unavailable("Not yet"));

        int checkedCount = movieTrackingService.checkActiveTrackings();

        // Only rec2 and rec3 should be checked
        assertEquals(2, checkedCount);
        verify(ticketAvailabilityChecker, never()).check(rec1);
        verify(ticketAvailabilityChecker).check(rec2);
        verify(ticketAvailabilityChecker).check(rec3);
    }

    @Test
    void checkActiveTrackings_HandlesTransientFailure_IncrementsFailuresButDoesNotPause() {
        when(movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE)).thenReturn(List.of(tracking));
        when(ticketAvailabilityChecker.check(tracking)).thenThrow(new RuntimeException("Automation timeout"));

        int checkedCount = movieTrackingService.checkActiveTrackings();

        assertEquals(1, checkedCount);
        assertEquals(TrackingStatus.ACTIVE, tracking.getStatus());
        assertEquals(1, tracking.getConsecutiveFailures());
        assertEquals("Automation timeout", tracking.getLastError());
        verify(telegramNotificationService, never()).sendNotification(any(), any());
    }

    @Test
    void checkActiveTrackings_HandlesPersistentFailure_SuspendsAndAlerts() {
        tracking.setConsecutiveFailures(2); // Next failure will make it 3 (maxRetries)
        when(movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE)).thenReturn(List.of(tracking));
        when(ticketAvailabilityChecker.check(tracking)).thenThrow(new RuntimeException("Anti-bot block"));

        int checkedCount = movieTrackingService.checkActiveTrackings();

        assertEquals(1, checkedCount);
        assertEquals(TrackingStatus.PAUSED, tracking.getStatus());
        assertEquals(3, tracking.getConsecutiveFailures());
        assertEquals("Anti-bot block", tracking.getLastError());
        verify(telegramNotificationService).sendNotification(eq(tracking), contains("Suspended"));
    }

    @Test
    void checkActiveTrackings_SuccessResetsFailures() {
        tracking.setConsecutiveFailures(2);
        tracking.setLastError("Old error");
        when(movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE)).thenReturn(List.of(tracking));
        when(ticketAvailabilityChecker.check(tracking)).thenReturn(TicketAvailabilityResult.unavailable("Still checking"));

        movieTrackingService.checkActiveTrackings();

        assertEquals(0, tracking.getConsecutiveFailures());
        assertNull(tracking.getLastError());
    }

    @Test
    void cancel_SetsStatusToCancelled() {
        when(movieTrackingRepository.findById(1L)).thenReturn(java.util.Optional.of(tracking));
        when(movieTrackingRepository.save(tracking)).thenReturn(tracking);

        MovieTrackingResponse response = movieTrackingService.cancel(1L);

        assertEquals(TrackingStatus.CANCELLED, response.status());
        assertEquals(TrackingStatus.CANCELLED, tracking.getStatus());
        verify(movieTrackingRepository).save(tracking);
    }

    @Test
    void checkActiveTrackings_ExactMatch_SendsExactMatchNotification() {
        tracking.setPreferredTheatre("PVP");
        tracking.setPreferredShowTime("Evening");
        when(movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE)).thenReturn(List.of(tracking));
        when(ticketAvailabilityChecker.check(tracking))
                .thenReturn(TicketAvailabilityResult.available("https://bms.com/exact", "Found PVP Evening", com.adity.movietickets.enums.MatchLevel.EXACT_MATCH));

        movieTrackingService.checkActiveTrackings();

        verify(telegramNotificationService).sendNotification(eq(tracking), contains("EXACT MATCH FOUND"));
    }

    @Test
    void checkActiveTrackings_TheatreFallback_SendsTheatreFallbackNotification() {
        tracking.setPreferredTheatre("PVP");
        tracking.setPreferredShowTime("Evening");
        when(movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE)).thenReturn(List.of(tracking));
        when(ticketAvailabilityChecker.check(tracking))
                .thenReturn(TicketAvailabilityResult.available("https://bms.com/fallback-t", "Found PVP Morning", com.adity.movietickets.enums.MatchLevel.THEATRE_FALLBACK));

        movieTrackingService.checkActiveTrackings();

        verify(telegramNotificationService).sendNotification(eq(tracking), contains("THEATRE MATCH ONLY (FALLBACK)"));
    }

    @Test
    void checkActiveTrackings_ShowtimeFallback_SendsShowtimeFallbackNotification() {
        tracking.setPreferredTheatre("PVP");
        tracking.setPreferredShowTime("Evening");
        when(movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE)).thenReturn(List.of(tracking));
        when(ticketAvailabilityChecker.check(tracking))
                .thenReturn(TicketAvailabilityResult.available("https://bms.com/fallback-s", "Found INOX Evening", com.adity.movietickets.enums.MatchLevel.SHOWTIME_FALLBACK));

        movieTrackingService.checkActiveTrackings();

        verify(telegramNotificationService).sendNotification(eq(tracking), contains("SHOWTIME MATCH ONLY (FALLBACK)"));
    }

    @Test
    void checkActiveTrackings_AnyMatch_SendsAnyMatchNotification() {
        tracking.setPreferredTheatre("PVP");
        tracking.setPreferredShowTime("Evening");
        when(movieTrackingRepository.findByStatus(TrackingStatus.ACTIVE)).thenReturn(List.of(tracking));
        when(ticketAvailabilityChecker.check(tracking))
                .thenReturn(TicketAvailabilityResult.available("https://bms.com/any", "Found INOX Morning", com.adity.movietickets.enums.MatchLevel.ANY_MATCH));

        movieTrackingService.checkActiveTrackings();

        verify(telegramNotificationService).sendNotification(eq(tracking), contains("GENERAL AVAILABILITY ALERT"));
    }

}
