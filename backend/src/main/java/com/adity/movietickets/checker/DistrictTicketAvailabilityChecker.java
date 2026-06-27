package com.adity.movietickets.checker;

import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.enums.TicketProvider;
import org.springframework.stereotype.Component;

@Component
public class DistrictTicketAvailabilityChecker implements ProviderTicketAvailabilityChecker {

    private static final String MOVIES_URL = "https://www.district.in/movies/";

    private final PlaywrightPageReader pageReader;

    public DistrictTicketAvailabilityChecker(PlaywrightPageReader pageReader) {
        this.pageReader = pageReader;
    }

    @Override
    public TicketProvider provider() {
        return TicketProvider.DISTRICT;
    }

    @Override
    public TicketAvailabilityResult check(MovieTracking tracking) {
        PageSnapshot snapshot = pageReader.read(MOVIES_URL);

        if (containsIgnoreCase(snapshot.bodyText(), tracking.getMovieName())) {
            return TicketAvailabilityResult.available(
                    snapshot.finalUrl(),
                    "District lists " + tracking.getMovieName() + " on its movies page"
            );
        }

        return TicketAvailabilityResult.unavailable(
                "District does not currently list " + tracking.getMovieName() + " on its movies page"
        );
    }

    private boolean containsIgnoreCase(String text, String value) {
        return text != null && value != null && text.toLowerCase().contains(value.toLowerCase());
    }
}
