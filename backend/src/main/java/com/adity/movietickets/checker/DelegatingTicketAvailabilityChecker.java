package com.adity.movietickets.checker;

import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.enums.TicketProvider;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!fake")
public class DelegatingTicketAvailabilityChecker implements TicketAvailabilityChecker {

    private final List<ProviderTicketAvailabilityChecker> providerCheckers;

    public DelegatingTicketAvailabilityChecker(List<ProviderTicketAvailabilityChecker> providerCheckers) {
        this.providerCheckers = providerCheckers;
    }

    @Override
    public TicketAvailabilityResult check(MovieTracking tracking) {
        TicketProvider provider = tracking.getTicketProvider() == null
                ? TicketProvider.BOOKMYSHOW
                : tracking.getTicketProvider();

        return providerCheckers.stream()
                .filter(checker -> checker.provider() == provider)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No checker configured for provider " + provider))
                .check(tracking);
    }
}
