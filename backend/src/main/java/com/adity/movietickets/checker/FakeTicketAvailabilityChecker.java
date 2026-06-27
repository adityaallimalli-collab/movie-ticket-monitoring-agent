package com.adity.movietickets.checker;

import com.adity.movietickets.entity.MovieTracking;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
public class FakeTicketAvailabilityChecker implements TicketAvailabilityChecker {

    @Override
    public TicketAvailabilityResult check(MovieTracking tracking) {
        if (tracking.getMovieName().toLowerCase().contains("available")) {
            return TicketAvailabilityResult.available(
                    "https://example.com/bookings/" + tracking.getId(),
                    "Fake checker found tickets for " + tracking.getMovieName()
            );
        }

        return TicketAvailabilityResult.unavailable(
                "Fake checker did not find tickets for " + tracking.getMovieName()
        );
    }
}
