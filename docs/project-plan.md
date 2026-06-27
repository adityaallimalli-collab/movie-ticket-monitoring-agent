# Movie Ticket Monitoring Agent - Project Plan

## 1. Product Goal

Build a backend-first system that monitors movie ticket availability for selected movies, locations, theatres, and show preferences, then notifies the user when booking becomes available.

The first version will not automate login, OTP, payment, or final ticket booking. It will only detect availability and send a useful alert so the user can complete booking manually.

## 2. Current Status

The project has moved from planning to a working backend foundation.

Completed:

- Spring Boot backend created in `backend/`.
- MySQL database connection working.
- JPA entities created for users, movie tracking records, and notification logs.
- REST APIs created for movie tracking preferences.
- REST APIs created for reading notification history.
- Scheduler created to read active tracking records.
- Backend package structure reorganized into clear layers.
- Basic root health/status endpoint added.
- APIs tested from Postman.

Current package structure:

```text
com.adity.movietickets
  checker/     Ticket availability checking abstraction
  controller/   REST API controllers
  dto/          Request and response objects
  entity/       JPA database entities
  enums/        Enum types
  exception/    Custom exceptions and API exception handling
  repository/   Spring Data JPA repositories
  scheduler/    Scheduled background jobs
  service/      Business logic
```

## 3. Version 1 Scope

Version 1 should provide a reliable monitoring and alerting workflow.

Included:

- Add movie tracking preferences.
- Store tracking records in MySQL.
- Periodically check active tracking records.
- Detect ticket availability using browser automation.
- Send Telegram alerts when tickets are available.
- Save notification history.
- Let the user manually open the booking link and finish login/payment.

Not included in Version 1:

- Automatic login.
- OTP handling.
- Payment automation.
- Automatic seat booking.
- AI-based natural language input.
- Full Angular dashboard.

## 4. Main User Flow

```text
User creates a tracking preference
Backend stores it as ACTIVE
Scheduler runs periodically
Scheduler fetches ACTIVE tracking records
Ticket checker searches the booking website
If unavailable, backend updates last checked time
If available, backend saves booking URL/details
Backend sends Telegram notification
User opens booking link and books manually
```

## 5. API Plan

### Tracking APIs

```text
GET    /api/trackings
POST   /api/trackings
GET    /api/trackings/{id}
PUT    /api/trackings/{id}
PATCH  /api/trackings/{id}/pause
PATCH  /api/trackings/{id}/resume
DELETE /api/trackings/{id}
```

### Notification APIs

```text
GET /api/notifications
GET /api/trackings/{id}/notifications
```

### Status API

```text
GET /
```

## 6. Milestones

### Milestone 1: Backend Foundation

Status: Completed

Work:

- Create Spring Boot app.
- Configure MySQL.
- Create layered package structure.
- Create entities, repositories, DTOs, services, and controllers.
- Add tracking CRUD APIs.
- Add notification history read APIs.
- Add scheduler foundation.

### Milestone 2: Scheduler and Check Logging

Status: Next

Goal:

Make the scheduler perform a real monitoring cycle for each active tracking record.

Work:

- Create a `TicketAvailabilityChecker` interface. Completed.
- Create a temporary fake checker for testing. Completed.
- Update scheduler to call the checker for every active tracking record.
- Store `lastCheckedAt` after every attempt.
- Store `lastError` when a check fails.
- Add logs that clearly show what the scheduler checked.

Expected result:

- Scheduler can process active records without using Playwright yet.
- We can test the full monitoring flow safely with fake availability results.

### Milestone 3: Ticket Detection With Playwright

Status: Planned

Goal:

Use Playwright Java to inspect the booking website and detect whether tickets are available.

Work:

- Add Playwright Java dependency.
- Add provider support for BookMyShow and District. Ticket provider support added.
- Create a real checker implementation.
- Open the booking website.
- Search by movie name and location.
- Detect available theatres and shows.
- Capture useful booking URL.
- Handle website errors and selector failures cleanly.

Expected result:

- Backend can determine availability from the real booking website.

### Milestone 4: Telegram Notifications

Status: Planned

Goal:

Send a notification when tickets become available.

Work:

- Add Telegram bot configuration.
- Add notification service.
- Send message with movie, location, theatre/show details, and booking link.
- Save notification log with status `SENT` or `FAILED`.
- Avoid duplicate notifications for the same availability event.

Expected result:

- User receives a Telegram alert when tickets open.

### Milestone 5: Monitoring Improvements

Status: Planned

Goal:

Make the monitoring behavior safer and more useful.

Work:

- Add retry handling.
- Add configurable check interval.
- Add status transitions such as `ACTIVE`, `PAUSED`, `FOUND`, and `CANCELLED`.
- Decide whether a tracking should stop after tickets are found.
- Add better error messages for failed checks.

Expected result:

- The backend can run for longer periods with understandable logs and states.

### Milestone 6: Frontend Dashboard

Status: Future

Goal:

Create an Angular dashboard for managing tracking records.

Work:

- Create Angular app in `frontend/`.
- Add tracking form.
- Show active tracking records.
- Add pause/resume/delete actions.
- Show notification history.
- Show last checked time and last error.

Expected result:

- User can manage monitoring without Postman.

### Milestone 7: Smart Booking Preferences

Status: Future

Goal:

Support more detailed theatre, show, and seat preferences.

Work:

- Add theatre filters.
- Add show time filters.
- Add preferred seat strategy.
- Add fallback theatre/show/seat logic.

Expected result:

- Alerts become more precise and match the user's booking preferences.

### Milestone 8: AI Layer

Status: Future

Goal:

Allow the user to describe tracking preferences in natural language.

Example:

```text
Track Coolie in Vijayawada, evening show, preferably PVP, two middle-row seats.
```

Work:

- Add Spring AI integration.
- Convert natural language into structured tracking preferences.
- Validate AI-generated preferences before saving.

Expected result:

- User can create tracking records using plain English.

## 7. Technical Decisions

- Backend-first development.
- Use MySQL as the main database.
- Use JPA auto-DDL during early development.
- Convert schema to migrations later if needed.
- Keep login, OTP, and payment manual.
- Use Playwright only for availability detection.
- Use Telegram for first notification channel.
- Add Angular only after backend monitoring is stable.

## 8. Known Risks

- Ticketing websites can change their UI.
- Anti-bot protections may block automation.
- Playwright selectors may need frequent updates.
- Login and payment automation would create security and reliability risks, so they are out of scope.
- Duplicate notifications must be handled carefully.

## 9. Immediate Next Step

Start Milestone 4:

1. Add Telegram bot configuration.
2. Create notification service.
3. Send Telegram message when tickets are found.
4. Save notification logs.
5. Prevent duplicate notifications for the same found tracking.
