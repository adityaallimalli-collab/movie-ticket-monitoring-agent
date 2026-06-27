# Milestone 3 - Ticket Detection With Playwright

## 1. Milestone Goal

The goal of Milestone 3 was to replace the fake-only checker flow with real browser-based ticket detection using Playwright Java.

By the end of this milestone, the backend should be able to:

- Use Playwright from the scheduler flow.
- Support more than one ticket provider.
- Check BookMyShow public movie listings.
- Check District public movie listings.
- Store real provider check results in `tracking_check_log`.
- Continue using the same scheduler and service flow built in Milestone 2.

This milestone focuses on public movie listing detection. Theatre-level, showtime-level, and seat-level detection are intentionally left for later because those flows are more dynamic and may require deeper site-specific selector work.

## 2. What We Built

### Playwright Dependency

We added Playwright Java to the backend Maven dependencies.

File:

```text
backend/pom.xml
```

Dependency:

```xml
<dependency>
    <groupId>com.microsoft.playwright</groupId>
    <artifactId>playwright</artifactId>
    <version>1.45.1</version>
</dependency>
```

Why Playwright:

- It can open real browser pages.
- It can read dynamic pages rendered by JavaScript.
- It supports Chromium, Firefox, and WebKit.
- It is suitable for later theatre/show/seat workflows.

Interview explanation:

> I added Playwright because ticketing websites are dynamic and may not expose all availability information through simple HTML. Playwright lets the backend open the page like a browser and inspect rendered content.

## 3. Ticket Provider Support

We added a provider enum:

```text
enums/TicketProvider.java
```

Values:

```text
BOOKMYSHOW
DISTRICT
```

We also added `ticketProvider` to movie tracking preferences.

Updated files:

```text
entity/MovieTracking.java
dto/MovieTrackingRequest.java
dto/MovieTrackingResponse.java
service/MovieTrackingService.java
```

Example request:

```json
{
  "movieName": "Peddi",
  "location": "Vijayawada",
  "ticketProvider": "BOOKMYSHOW",
  "preferredTheatre": "PVP",
  "preferredShowTime": "Evening",
  "preferredSeats": "F7,F8"
}
```

Why this matters:

The project needs to check multiple websites. The tracking record must know which provider should be used.

Interview explanation:

> I added a `ticketProvider` field so each tracking record can decide whether it should be checked on BookMyShow or District. This keeps provider-specific logic separated instead of hardcoding one website into the scheduler.

## 4. Provider-Based Checker Design

We kept the original interface from Milestone 2:

```text
checker/TicketAvailabilityChecker.java
```

Then added provider-specific checker support:

```text
checker/ProviderTicketAvailabilityChecker.java
checker/DelegatingTicketAvailabilityChecker.java
```

### ProviderTicketAvailabilityChecker

This interface is implemented by each real provider checker.

It exposes:

```java
TicketProvider provider();
TicketAvailabilityResult check(MovieTracking tracking);
```

### DelegatingTicketAvailabilityChecker

This class is the main checker used by the scheduler.

It:

- Reads `tracking.getTicketProvider()`.
- Finds the matching provider checker.
- Delegates the check to that provider.

Why this is useful:

The scheduler still depends on only one interface:

```text
TicketAvailabilityChecker
```

The scheduler does not need to know whether the record uses BookMyShow or District.

Interview explanation:

> I used a delegating checker pattern. The scheduler calls one `TicketAvailabilityChecker`, and that checker routes the request to the correct provider implementation based on the tracking record's provider. This keeps the scheduler independent of provider-specific logic.

## 5. Fake Checker Kept for Testing

The fake checker still exists:

```text
checker/FakeTicketAvailabilityChecker.java
```

But it now runs only under the Spring profile:

```text
fake
```

Why:

- Real runs should use Playwright providers.
- Development/testing can still use fake behavior when needed.

Interview explanation:

> I kept the fake checker behind a Spring profile so I can still test the scheduler without hitting real websites. This is useful for local development and automated tests.

## 6. PlaywrightPageReader

File:

```text
checker/PlaywrightPageReader.java
```

Purpose:

Provides shared browser-reading logic for provider checkers.

It:

- Starts Playwright.
- Launches Chromium.
- Opens a URL.
- Waits for DOM content to load.
- Reads the page body text.
- Returns a `PageSnapshot`.

Related file:

```text
checker/PageSnapshot.java
```

Fields:

```text
finalUrl
bodyText
```

Why this class exists:

BookMyShow and District both need browser page reading. Keeping that shared logic in one class avoids duplication.

Interview explanation:

> I extracted browser page reading into `PlaywrightPageReader` so provider checkers can focus on provider-specific availability logic instead of repeating Playwright setup code.

## 7. BookMyShow Checker

File:

```text
checker/BookMyShowTicketAvailabilityChecker.java
```

Current behavior:

- Builds a city-specific BookMyShow movies URL.
- Example:

```text
https://in.bookmyshow.com/explore/movies-vijayawada
```

- Opens it with Playwright.
- Reads rendered page text.
- Checks whether the movie name appears on the page.

If movie name is found:

```text
AVAILABLE
```

If movie name is not found:

```text
UNAVAILABLE
```

Current limitation:

This checks whether the movie is listed for the city. It does not yet confirm theatre, showtime, or seat availability.

## 8. District Checker

File:

```text
checker/DistrictTicketAvailabilityChecker.java
```

Current behavior:

- Opens District movies page:

```text
https://www.district.in/movies/
```

- Reads rendered page text.
- Checks whether the movie name appears on the page.

Observed test result:

- `Peddi` was found on District.
- Tracking changed to `FOUND`.
- Check log was saved as `AVAILABLE`.

Current limitation:

This checks whether the movie is listed on District's public movies page. City-specific and theatre-specific filtering can be added later.

## 9. Configuration Added

File:

```text
backend/src/main/resources/application.yml
```

Added Playwright configuration:

```yaml
app:
  playwright:
    headless: ${PLAYWRIGHT_HEADLESS:true}
    timeout-ms: ${PLAYWRIGHT_TIMEOUT_MS:15000}
```

Meaning:

- `PLAYWRIGHT_HEADLESS=true` runs the browser invisibly.
- `PLAYWRIGHT_TIMEOUT_MS=15000` controls page load/body read timeout.

We also moved the database password back to environment variables:

```text
DB_PASSWORD
```

This avoids storing the local MySQL password directly in source code.

## 10. First-Time Browser Download

When Playwright ran for the first time, it downloaded browser binaries.

The console showed downloads for:

- Chromium
- Firefox
- WebKit
- FFMPEG

Some downloads initially failed from one CDN and retried from another mirror. This was normal first-time Playwright setup.

Interview explanation:

> Playwright needs browser binaries. On the first run it downloaded the required browsers. After that, the binaries are cached locally and reused.

## 11. APIs Tested

Existing APIs continued to work:

```text
POST /api/trackings
GET /api/trackings
GET /api/checks
GET /api/trackings/{id}/checks
```

BookMyShow test:

```json
{
  "movieName": "Peddi",
  "location": "Vijayawada",
  "ticketProvider": "BOOKMYSHOW",
  "preferredTheatre": "PVP",
  "preferredShowTime": "Evening",
  "preferredSeats": "F7,F8"
}
```

Result observed:

```text
UNAVAILABLE
```

District test:

```json
{
  "movieName": "Peddi",
  "location": "Vijayawada",
  "ticketProvider": "DISTRICT",
  "preferredTheatre": "PVP",
  "preferredShowTime": "Evening",
  "preferredSeats": "F7,F8"
}
```

Result observed:

```text
AVAILABLE
```

The District tracking moved to:

```text
FOUND
```

And scheduler stopped checking it because only `ACTIVE` records are checked.

## 12. Scheduler Behavior After Milestone 3

The scheduler flow is now:

```text
Fetch ACTIVE trackings
Read tracking provider
Delegate to provider checker
Open provider page with Playwright
Search rendered page text for movie name
Save AVAILABLE / UNAVAILABLE / FAILED check log
Update tracking status and booking URL if available
```

The scheduler itself did not need provider-specific code.

That is the main architectural win of Milestone 3.

## 13. Known Limitations

Current implementation detects listing-level availability, not final bookable show availability.

Limitations:

- BookMyShow checker checks city movie listing page.
- District checker checks public movies page.
- Theatre filtering is not implemented yet.
- Showtime filtering is not implemented yet.
- Seat availability is not implemented yet.
- Booking-site UI changes may require selector updates.
- Anti-bot protections may affect future deeper automation.

This is acceptable for Milestone 3 because the goal was to prove Playwright integration and provider routing.

## 14. Key Design Decisions

### Provider-specific classes

Each ticket provider has its own checker class.

This avoids one large class filled with provider-specific conditions.

### Shared Playwright reader

Common browser logic is in `PlaywrightPageReader`.

This reduces duplication.

### Keep scheduler unchanged

The scheduler still calls the service, and the service still calls `TicketAvailabilityChecker`.

This proves the interface-based design from Milestone 2 was useful.

### Environment-based DB password

The local database password is not stored in `application.yml`.

It should be set through Eclipse Run Configurations or environment variables.

## 15. Interview Summary

Short explanation:

> In Milestone 3, I integrated Playwright Java into the scheduler flow and added provider-based checking for BookMyShow and District. I added a `ticketProvider` field to each tracking record, created provider-specific checker classes, and used a delegating checker to route each tracking record to the correct provider. The scheduler flow remained unchanged because it still depends on the `TicketAvailabilityChecker` interface.

Detailed explanation:

> The main design goal was to support multiple ticket websites without tightly coupling the scheduler to any one website. I added a `TicketProvider` enum and provider-specific implementations for BookMyShow and District. A delegating checker reads the provider from the tracking record and calls the matching checker. Each checker uses a shared `PlaywrightPageReader` to open public movie pages and inspect rendered content. Results are saved using the existing check-log system from Milestone 2. This completed the first real browser-based availability detection flow while keeping the architecture extensible for deeper theatre and showtime checks later.

## 16. What Comes Next

Next milestone:

```text
Milestone 4 - Telegram Notifications
```

Planned work:

- Add Telegram bot configuration.
- Add notification service.
- Send alert when tracking becomes `FOUND`.
- Store notification result in `notification_log`.
- Prevent duplicate notifications.

Future Playwright improvements:

- Open specific movie detail page.
- Detect theatres.
- Detect showtimes.
- Match preferred theatre and show time.
- Capture more useful booking links.
