package com.adity.movietickets.checker;

import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.enums.MatchLevel;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Profile("fake")
public class FakeTicketAvailabilityChecker implements TicketAvailabilityChecker {

    private record MockShow(String theatre, String showtime) {}

    private static final List<MockShow> MOCK_SHOWS = List.of(
            new MockShow("INOX", "Morning"),
            new MockShow("INOX", "Evening"),
            new MockShow("Cinepolis", "Afternoon")
    );

    @Override
    public TicketAvailabilityResult check(MovieTracking tracking) {
        String movieName = tracking.getMovieName().toLowerCase();

        if (movieName.contains("fail")) {
            throw new RuntimeException("Simulated scraper failure");
        }

        if (!movieName.contains("available")) {
            return TicketAvailabilityResult.unavailable(
                    "Fake checker did not find tickets for " + tracking.getMovieName()
            );
        }

        String prefTheatre = tracking.getPreferredTheatre();
        String prefShowtime = tracking.getPreferredShowTime();

        boolean hasPrefTheatre = prefTheatre != null && !prefTheatre.isBlank();
        boolean hasPrefShowtime = prefShowtime != null && !prefShowtime.isBlank();

        // If no preferences are set, it's an exact match for general availability
        if (!hasPrefTheatre && !hasPrefShowtime) {
            return TicketAvailabilityResult.available(
                    "https://example.com/bookings/" + tracking.getId(),
                    "Fake checker found tickets for " + tracking.getMovieName() + " (General Availability)",
                    MatchLevel.EXACT_MATCH
            );
        }

        boolean exactMatchFound = false;
        boolean theatreMatchFound = false;
        boolean showtimeMatchFound = false;

        String matchedTheatre = null;
        String matchedShowtime = null;

        for (MockShow show : MOCK_SHOWS) {
            boolean tMatches = hasPrefTheatre && containsIgnoreCase(show.theatre(), prefTheatre);
            boolean sMatches = hasPrefShowtime && containsIgnoreCase(show.showtime(), prefShowtime);

            if (hasPrefTheatre && hasPrefShowtime) {
                if (tMatches && sMatches) {
                    exactMatchFound = true;
                    matchedTheatre = show.theatre();
                    matchedShowtime = show.showtime();
                    break;
                } else if (tMatches) {
                    theatreMatchFound = true;
                    matchedTheatre = show.theatre();
                    matchedShowtime = show.showtime(); // fallback showtime
                } else if (sMatches) {
                    showtimeMatchFound = true;
                    matchedTheatre = show.theatre(); // fallback theatre
                    matchedShowtime = show.showtime();
                }
            } else if (hasPrefTheatre) {
                if (tMatches) {
                    exactMatchFound = true;
                    matchedTheatre = show.theatre();
                    matchedShowtime = show.showtime();
                    break;
                }
            } else if (hasPrefShowtime) {
                if (sMatches) {
                    exactMatchFound = true;
                    matchedTheatre = show.theatre();
                    matchedShowtime = show.showtime();
                    break;
                }
            }
        }

        String bookingUrl = "https://example.com/bookings/" + tracking.getId();

        if (exactMatchFound) {
            return TicketAvailabilityResult.available(
                    bookingUrl,
                    String.format("Found exact match at %s for the %s show.", matchedTheatre, matchedShowtime),
                    MatchLevel.EXACT_MATCH
            );
        }

        if (hasPrefTheatre && hasPrefShowtime) {
            if (theatreMatchFound) {
                return TicketAvailabilityResult.available(
                        bookingUrl,
                        String.format("Found preferred theatre %s but only with %s show.", matchedTheatre, matchedShowtime),
                        MatchLevel.THEATRE_FALLBACK
                );
            }
            if (showtimeMatchFound) {
                return TicketAvailabilityResult.available(
                        bookingUrl,
                        String.format("Found preferred showtime %s but at %s instead.", matchedShowtime, matchedTheatre),
                        MatchLevel.SHOWTIME_FALLBACK
                );
            }
        }

        // If none of the preferences match but the movie is available generally
        return TicketAvailabilityResult.available(
                bookingUrl,
                "Tickets are available, but not at your preferred theatre/showtime. Alternative: INOX Morning/Evening.",
                MatchLevel.ANY_MATCH
        );
    }

    private boolean containsIgnoreCase(String source, String target) {
        return source != null && target != null && source.toLowerCase().contains(target.toLowerCase());
    }
}
