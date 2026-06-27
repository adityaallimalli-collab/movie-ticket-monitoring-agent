package com.adity.movietickets.checker;

import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.enums.TicketProvider;

public interface ProviderTicketAvailabilityChecker {

    TicketProvider provider();

    TicketAvailabilityResult check(MovieTracking tracking);
}
