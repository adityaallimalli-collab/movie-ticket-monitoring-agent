package com.adity.movietickets.checker;

import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.enums.MatchLevel;
import com.adity.movietickets.enums.TicketProvider;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.WaitUntilState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class BookMyShowTicketAvailabilityChecker implements ProviderTicketAvailabilityChecker {

    private static final Logger log = LoggerFactory.getLogger(BookMyShowTicketAvailabilityChecker.class);
    private static final String BASE_URL = "https://in.bookmyshow.com/explore/movies-";

    private final boolean headless;
    private final double timeoutMs;

    public BookMyShowTicketAvailabilityChecker(
            @Value("${app.playwright.headless:true}") boolean headless,
            @Value("${app.playwright.timeout-ms:30000}") double timeoutMs
    ) {
        this.headless = headless;
        this.timeoutMs = timeoutMs;
    }

    @Override
    public TicketProvider provider() {
        return TicketProvider.BOOKMYSHOW;
    }

    @Override
    public TicketAvailabilityResult check(MovieTracking tracking) {
        String citySlug = slug(tracking.getLocation());
        String url = BASE_URL + citySlug;

        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                     .setHeadless(headless)
                     .setArgs(java.util.List.of(
                             "--disable-gpu",
                             "--disable-dev-shm-usage",
                             "--no-sandbox"
                     )));
             BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                     .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                     .setViewportSize(1280, 800)
                     .setLocale("en-US"))) {
            
            Page page = context.newPage();
            page.setDefaultTimeout(timeoutMs);
            
            // 1. Navigate to explore movies page
            page.navigate(url, new Page.NavigateOptions()
                     .setWaitUntil(WaitUntilState.DOMCONTENTLOADED)
                     .setTimeout(timeoutMs));

            // Wait for movie card elements to render/hydrate on the page
            try {
                page.locator("a[href*='/movies/']").first().waitFor(new Locator.WaitForOptions().setTimeout(timeoutMs));
            } catch (Exception e) {
                // Ignore timeout, proceed with reading whatever content loaded
            }

            String bodyText = page.locator("body").innerText(new Locator.InnerTextOptions().setTimeout(timeoutMs));
            
            if (!containsIgnoreCase(bodyText, tracking.getMovieName())) {
                log.warn("BookMyShow scraper did not find movie '{}'. Current URL: {}. Body Text Snippet: {}", 
                        tracking.getMovieName(), page.url(), bodyText.length() > 600 ? bodyText.substring(0, 600) : bodyText);
                return TicketAvailabilityResult.unavailable(
                        "BookMyShow does not currently list " + tracking.getMovieName() + " in " + tracking.getLocation()
                );
            }

            String prefTheatre = tracking.getPreferredTheatre();
            String prefShowtime = tracking.getPreferredShowTime();

            boolean hasPrefTheatre = prefTheatre != null && !prefTheatre.isBlank();
            boolean hasPrefShowtime = prefShowtime != null && !prefShowtime.isBlank();

            // If no filters are specified, listing-level check is enough!
            if (!hasPrefTheatre && !hasPrefShowtime) {
                return TicketAvailabilityResult.available(
                        page.url(),
                        "BookMyShow lists " + tracking.getMovieName() + " in " + tracking.getLocation(),
                        MatchLevel.EXACT_MATCH
                );
            }

            // 2. Locate the movie card link and navigate to detail page
            Locator cardLink = page.locator("a").filter(new Locator.FilterOptions().setHasText(tracking.getMovieName())).first();
            if (cardLink.count() == 0) {
                // Fallback to searching all links if exact match filter sets text too broadly
                cardLink = page.locator("a[href*='/movies/']").filter(new Locator.FilterOptions().setHasText(tracking.getMovieName())).first();
            }

            if (cardLink.count() == 0) {
                return TicketAvailabilityResult.unavailable(
                        "Movie listed on explore page, but failed to find detail link for " + tracking.getMovieName()
                );
            }

            String href = cardLink.getAttribute("href");
            if (href == null || href.isBlank()) {
                return TicketAvailabilityResult.unavailable(
                        "Movie detail link has empty href for " + tracking.getMovieName()
                );
            }

            String detailUrl = href.startsWith("http") ? href : "https://in.bookmyshow.com" + href;
            page.navigate(detailUrl, new Page.NavigateOptions()
                    .setWaitUntil(WaitUntilState.DOMCONTENTLOADED)
                    .setTimeout(timeoutMs));

            // 3. Click "Book tickets" button - wait for dynamic elements to load/hydrate
            Locator bookBtn = page.locator("text=Book tickets").first();
            try {
                bookBtn.waitFor(new Locator.WaitForOptions().setTimeout(5000));
            } catch (Exception e) {
                // Try fallback locator if text locator fails
                bookBtn = page.locator("button").filter(new Locator.FilterOptions().setHasText("Book tickets")).first();
                try {
                    bookBtn.waitFor(new Locator.WaitForOptions().setTimeout(2000));
                } catch (Exception ex) {
                    // Ignore, count check below will handle failure
                }
            }

            if (bookBtn.count() == 0) {
                return TicketAvailabilityResult.unavailable(
                        "Movie details loaded, but 'Book tickets' button not found for " + tracking.getMovieName()
                );
            }

            bookBtn.click();
            page.waitForTimeout(2000); // Wait for potential language select redirect

            // Check if there is a language format modal/options list
            Locator dialogOption = page.locator("div[role='dialog'] a, div.language-format-options a, ul.language-list a").first();
            if (dialogOption.count() > 0) {
                dialogOption.click();
                page.waitForTimeout(2000);
            }



            // 4. We should now be on the showtimes page. Let's read all venues and showtimes!
            Locator venueRows = page.locator("li.w-theater, .theater-container, .listing-info");
            int rowCount = venueRows.count();
            if (rowCount == 0) {
                // Try selecting via venue name elements
                venueRows = page.locator("a.__venue-name, .venue-name, .theater-name");
                rowCount = venueRows.count();
            }

            if (rowCount == 0) {
                // Fallback: If we can't find venue rows structure, scan body text for matching keywords
                String showtimesPageText = page.locator("body").innerText();
                


                boolean tMatches = hasPrefTheatre && containsIgnoreCase(showtimesPageText, prefTheatre);
                boolean sMatches = hasPrefShowtime && containsIgnoreCase(showtimesPageText, prefShowtime);
                
                if (hasPrefTheatre && hasPrefShowtime) {
                    if (tMatches && sMatches) {
                        return TicketAvailabilityResult.available(page.url(), "Found matching theatre and showtime (via text scan).", MatchLevel.EXACT_MATCH);
                    } else if (tMatches) {
                        return TicketAvailabilityResult.available(page.url(), "Found preferred theatre, but could not confirm showtime (via text scan).", MatchLevel.THEATRE_FALLBACK);
                    } else if (sMatches) {
                        return TicketAvailabilityResult.available(page.url(), "Found preferred showtime, but at alternative theatre (via text scan).", MatchLevel.SHOWTIME_FALLBACK);
                    }
                } else if (hasPrefTheatre && tMatches) {
                    return TicketAvailabilityResult.available(page.url(), "Found preferred theatre (via text scan).", MatchLevel.EXACT_MATCH);
                } else if (hasPrefShowtime && sMatches) {
                    return TicketAvailabilityResult.available(page.url(), "Found preferred showtime (via text scan).", MatchLevel.EXACT_MATCH);
                }

                return TicketAvailabilityResult.available(
                        page.url(),
                        "Tickets are available in the city, but preferences could not be verified.",
                        MatchLevel.ANY_MATCH
                );
            }



            // Parse list of venues
            boolean exactMatchFound = false;
            boolean theatreMatchFound = false;
            boolean showtimeMatchFound = false;

            String matchedTheatre = null;
            String matchedShowtime = null;

            for (int i = 0; i < rowCount; i++) {
                Locator row = venueRows.nth(i);
                
                // Get theatre name
                String name = "";
                try {
                    Locator nameLoc = row.locator(".venue-name, a.__venue-name, .theater-name, a").first();
                    name = nameLoc.count() > 0 ? nameLoc.innerText() : row.innerText().split("\n")[0];
                } catch (Exception e) {
                    continue;
                }

                if (name == null || name.isBlank()) continue;

                // Find showtimes under this row
                Locator showtimePills = row.locator(".showtime-pill, .time-info, .showtime, a.showtime, div.showtime");
                int pillCount = showtimePills.count();
                if (pillCount == 0) {
                    showtimePills = row.locator("a, button, div").filter(new Locator.FilterOptions().setHasText("M")); // match e.g. AM/PM
                    pillCount = showtimePills.count();
                }

                boolean tMatches = hasPrefTheatre && containsIgnoreCase(name, prefTheatre);

                for (int j = 0; j < pillCount; j++) {
                    String timeText = "";
                    try {
                        timeText = showtimePills.nth(j).innerText();
                    } catch (Exception e) {
                        continue;
                    }

                    if (timeText == null || timeText.isBlank()) continue;

                    boolean sMatches = hasPrefShowtime && matchesShowtime(timeText, prefShowtime);

                    if (hasPrefTheatre && hasPrefShowtime) {
                        if (tMatches && sMatches) {
                            exactMatchFound = true;
                            matchedTheatre = name;
                            matchedShowtime = timeText;
                            break;
                        } else if (tMatches) {
                            theatreMatchFound = true;
                            matchedTheatre = name;
                            matchedShowtime = timeText;
                        } else if (sMatches) {
                            showtimeMatchFound = true;
                            matchedTheatre = name;
                            matchedShowtime = timeText;
                        }
                    } else if (hasPrefTheatre) {
                        if (tMatches) {
                            exactMatchFound = true;
                            matchedTheatre = name;
                            matchedShowtime = timeText;
                            break;
                        }
                    } else if (hasPrefShowtime) {
                        if (sMatches) {
                            exactMatchFound = true;
                            matchedTheatre = name;
                            matchedShowtime = timeText;
                            break;
                        }
                    }
                }
                if (exactMatchFound) break;
            }

            if (exactMatchFound) {
                return TicketAvailabilityResult.available(
                        page.url(),
                        String.format("Found exact match at %s for the %s show.", matchedTheatre, matchedShowtime),
                        MatchLevel.EXACT_MATCH
                );
            }

            if (hasPrefTheatre && hasPrefShowtime) {
                if (theatreMatchFound) {
                    return TicketAvailabilityResult.available(
                            page.url(),
                            String.format("Found preferred theatre %s but only with %s show.", matchedTheatre, matchedShowtime),
                            MatchLevel.THEATRE_FALLBACK
                    );
                }
                if (showtimeMatchFound) {
                    return TicketAvailabilityResult.available(
                            page.url(),
                            String.format("Found preferred showtime %s but at %s instead.", prefShowtime, matchedTheatre),
                            MatchLevel.SHOWTIME_FALLBACK
                    );
                }
            }

            return TicketAvailabilityResult.available(
                    page.url(),
                    "Tickets are available in the city, but your preferences did not match.",
                    MatchLevel.ANY_MATCH
            );
        }
    }

    private boolean containsIgnoreCase(String text, String value) {
        return text != null && value != null && text.toLowerCase().contains(value.toLowerCase());
    }

    private String slug(String value) {
        return value == null ? "" : value.trim().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    private boolean matchesShowtime(String timeText, String preference) {
        if (timeText == null || preference == null) return false;
        String text = timeText.toLowerCase();
        String pref = preference.toLowerCase();

        if (pref.contains("morning")) {
            return text.contains("am") && (text.contains("8:") || text.contains("9:") || text.contains("10:") || text.contains("11:"));
        }
        if (pref.contains("afternoon")) {
            return text.contains("pm") && (text.contains("12:") || text.contains("1:") || text.contains("2:") || text.contains("3:"));
        }
        if (pref.contains("evening")) {
            return text.contains("pm") && (text.contains("4:") || text.contains("5:") || text.contains("6:") || text.contains("7:") || text.contains("8:"));
        }
        if (pref.contains("night")) {
            return (text.contains("pm") && (text.contains("9:") || text.contains("10:") || text.contains("11:")))
                    || (text.contains("am") && (text.contains("12:") || text.contains("1:") || text.contains("2:")));
        }

        if (pref.contains(":") || pref.matches("\\d+")) {
            String hour = pref.split(":")[0].replaceAll("\\D+", "");
            if (!hour.isEmpty()) {
                int hourInt = Integer.parseInt(hour);
                if (hourInt > 12) {
                    hourInt -= 12;
                }
                return text.contains(String.valueOf(hourInt) + ":");
            }
        }

        return text.contains(pref);
    }
}
