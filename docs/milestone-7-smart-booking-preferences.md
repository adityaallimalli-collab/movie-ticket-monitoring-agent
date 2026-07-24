# Milestone 7: Smart Booking Preferences

## Overview

Milestone 7 enhances the monitoring agent by introducing fine-grained preferences (preferred theatre and showtime) and a multi-level fallback match strategy (`MatchLevel`). Rather than returning a binary "available/unavailable" status, the agent evaluates whether ticket availability matches the exact user preferences or falls back gracefully to alternative showtimes or theatres.

---

## Technical Accomplishments

### 1. Match Level Hierarchy (`MatchLevel`)

Introduced the `MatchLevel` enumeration (`com.adity.movietickets.enums.MatchLevel`):
- `EXACT_MATCH`: The tickets match both the preferred theatre and showtime (or general listing if no filters specified).
- `THEATRE_FALLBACK`: Found tickets at the preferred theatre, but for a different showtime.
- `SHOWTIME_FALLBACK`: Found tickets at the preferred showtime, but at a different theatre in the city.
- `ANY_MATCH`: General ticket availability detected in the target location, but user-specified preferences could not be verified.

### 2. Scraper Selector Resilience & Dynamic Wait (`waitFor`)

Resolved timing race conditions in single-page application (SPA) scraping (BookMyShow & District):
- Added Playwright dynamic waiting (`.waitFor()`) on detail page call-to-action buttons (e.g. "Book tickets", "Select Cinema") prior to `.count()` checks.
- Eliminates hydration race conditions where backend Playwright checks returned `unavailable` prematurely due to client-side JS rendering latency.

### 3. Rich Notification Formatting

Enhanced Telegram alerts and check log entries:
- Telegram notifications clearly highlight match types (`🎟️ EXACT MATCH FOUND!`, `⚠️ THEATRE MATCH ONLY (FALLBACK)`, etc.).
- System console audit logs record descriptive messages matching the exact criteria found.

---

## System Architecture

```text
User Request / Frontend Dashboard
       │
       ▼
MovieTracking Preference (Location, Movie Name, Preferred Theatre, Preferred Showtime)
       │
       ▼
Scheduler -> TicketAvailabilityChecker (Playwright)
       │
       ├─► 1. Explore City Page (https://in.bookmyshow.com/explore/movies-{location})
       ├─► 2. Locate Movie Card & Dynamic URL (Extracts unique movie ID automatically)
       ├─► 3. Wait for Hydration & Click "Book tickets" Button
       └─► 4. Evaluate Venues & Showtimes against User Preferences
       │
       ▼
Return TicketAvailabilityResult (available/unavailable, matchLevel, bookingUrl, message)
       │
       ├─► Log to TrackingCheckLog (AVAILABLE / UNAVAILABLE / FAILED)
       └─► Dispatch Telegram Alert with formatted Match Level details
```

---

## Interview Preparation Q&A

### Q1: How do you handle client-side rendering latency in SPA scrapers without hardcoded sleep timers?
**Answer**: Hardcoded `Thread.sleep()` or fixed timeouts are brittle and slow down execution. Instead, we use Playwright's locator wait mechanism (`locator.waitFor(options)`). By waiting for key UI elements to mount in the DOM before performing count checks or clicks, the scraper adjusts dynamically to network speed and JavaScript hydration without failing prematurely.

### Q2: How does the system handle preference matching when user choices are partially available?
**Answer**: We implement a ranked fallback strategy using a `MatchLevel` enum (`EXACT_MATCH`, `THEATRE_FALLBACK`, `SHOWTIME_FALLBACK`, `ANY_MATCH`). The availability checker evaluates venue rows and showtime pills separately, returning the highest match level found along with contextual details in the alert message so the user can make an informed manual booking decision.
