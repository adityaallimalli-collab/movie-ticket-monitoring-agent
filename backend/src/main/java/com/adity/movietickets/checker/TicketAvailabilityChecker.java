package com.adity.movietickets.checker;

import com.adity.movietickets.entity.MovieTracking;

public interface TicketAvailabilityChecker {

    TicketAvailabilityResult check(MovieTracking tracking);
}
