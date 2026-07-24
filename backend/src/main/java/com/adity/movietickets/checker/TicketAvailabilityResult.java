package com.adity.movietickets.checker;

import com.adity.movietickets.enums.MatchLevel;

public record TicketAvailabilityResult(
        boolean available,
        String bookingUrl,
        String message,
        MatchLevel matchLevel
) {

    public static TicketAvailabilityResult available(String bookingUrl, String message) {
        return new TicketAvailabilityResult(true, bookingUrl, message, MatchLevel.EXACT_MATCH);
    }

    public static TicketAvailabilityResult available(String bookingUrl, String message, MatchLevel matchLevel) {
        return new TicketAvailabilityResult(true, bookingUrl, message, matchLevel);
    }

    public static TicketAvailabilityResult unavailable(String message) {
        return new TicketAvailabilityResult(false, null, message, MatchLevel.NO_MATCH);
    }
}
