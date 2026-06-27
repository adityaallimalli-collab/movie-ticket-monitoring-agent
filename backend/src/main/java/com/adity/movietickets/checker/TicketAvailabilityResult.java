package com.adity.movietickets.checker;

public record TicketAvailabilityResult(
        boolean available,
        String bookingUrl,
        String message
) {

    public static TicketAvailabilityResult available(String bookingUrl, String message) {
        return new TicketAvailabilityResult(true, bookingUrl, message);
    }

    public static TicketAvailabilityResult unavailable(String message) {
        return new TicketAvailabilityResult(false, null, message);
    }
}
