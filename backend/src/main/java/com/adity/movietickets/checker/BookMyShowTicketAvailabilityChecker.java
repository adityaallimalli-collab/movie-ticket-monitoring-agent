package com.adity.movietickets.checker;

import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.enums.TicketProvider;
import org.springframework.stereotype.Component;

@Component
public class BookMyShowTicketAvailabilityChecker implements ProviderTicketAvailabilityChecker {

    private static final String BASE_URL = "https://in.bookmyshow.com/explore/movies-";

    private final PlaywrightPageReader pageReader;

    public BookMyShowTicketAvailabilityChecker(PlaywrightPageReader pageReader) {
        this.pageReader = pageReader;
    }

    @Override
    public TicketProvider provider() {
        return TicketProvider.BOOKMYSHOW;
    }

    @Override
    public TicketAvailabilityResult check(MovieTracking tracking) {
        String citySlug = slug(tracking.getLocation());
        String url = BASE_URL + citySlug;
        PageSnapshot snapshot = pageReader.read(url);

        if (containsIgnoreCase(snapshot.bodyText(), tracking.getMovieName())) {
            return TicketAvailabilityResult.available(
                    snapshot.finalUrl(),
                    "BookMyShow lists " + tracking.getMovieName() + " in " + tracking.getLocation()
            );
        }

        return TicketAvailabilityResult.unavailable(
                "BookMyShow does not currently list " + tracking.getMovieName() + " in " + tracking.getLocation()
        );
    }

    private boolean containsIgnoreCase(String text, String value) {
        return text != null && value != null && text.toLowerCase().contains(value.toLowerCase());
    }

    private String slug(String value) {
        return value == null ? "" : value.trim().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }
}
