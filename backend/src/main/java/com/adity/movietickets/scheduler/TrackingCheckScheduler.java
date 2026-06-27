package com.adity.movietickets.scheduler;

import com.adity.movietickets.service.MovieTrackingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TrackingCheckScheduler {

    private static final Logger log = LoggerFactory.getLogger(TrackingCheckScheduler.class);

    private final MovieTrackingService movieTrackingService;

    public TrackingCheckScheduler(MovieTrackingService movieTrackingService) {
        this.movieTrackingService = movieTrackingService;
    }

    @Scheduled(fixedRateString = "${app.scheduler.tracking-check-fixed-rate-ms}")
    void checkActiveTrackings() {
        int checkedCount = movieTrackingService.checkActiveTrackings();
        log.info("Finished scheduled ticket check for {} active movie tracking records.", checkedCount);
    }
}
