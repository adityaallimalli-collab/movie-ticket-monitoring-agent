# Milestone 2 - Scheduler and Check Logging

## 1. Milestone Goal

The goal of Milestone 2 was to make the scheduler perform a real monitoring cycle instead of only reading active records.

By the end of this milestone, the backend should be able to:

- Fetch active movie tracking records.
- Run a ticket availability checker for each active record.
- Update each tracking record after a check.
- Store check results in the database.
- Expose APIs to view check history.
- Prove the scheduler flow before adding Playwright.

We intentionally used a fake checker in this milestone. This allowed us to test the backend flow safely before connecting to a real ticket website.

## 2. What We Built

### Checker Package

We added a new package:

```text
checker/
```

This package contains the abstraction for ticket availability checking.

Files created:

```text
checker/TicketAvailabilityChecker.java
checker/TicketAvailabilityResult.java
checker/FakeTicketAvailabilityChecker.java
```

## 3. TicketAvailabilityChecker

File:

```text
checker/TicketAvailabilityChecker.java
```

Purpose:

Defines the contract for any ticket checker implementation.

```java
TicketAvailabilityResult check(MovieTracking tracking);
```

Why this is important:

The scheduler and service do not need to know whether the checker is fake, Playwright-based, or something else. They only depend on the interface.

Interview explanation:

> I introduced a `TicketAvailabilityChecker` interface to decouple the scheduling workflow from the actual ticket website automation. This lets me first test the monitoring flow with a fake implementation, and later replace it with a Playwright implementation without changing the scheduler logic.

## 4. TicketAvailabilityResult

File:

```text
checker/TicketAvailabilityResult.java
```

Purpose:

Represents the output of a ticket check.

Fields:

- `available`
- `bookingUrl`
- `message`

Factory methods:

```java
available(String bookingUrl, String message)
unavailable(String message)
```

Why this is useful:

It gives the service a clean result object instead of returning raw strings or booleans.

Interview explanation:

> I used a result object because availability checking has more than one output. We need to know whether tickets are available, but also need a booking URL and a human-readable message for logs and future notifications.

## 5. FakeTicketAvailabilityChecker

File:

```text
checker/FakeTicketAvailabilityChecker.java
```

Purpose:

Provides a controlled fake checker for testing the monitoring flow.

Current fake rule:

```text
movieName contains "available" -> tickets found
otherwise -> tickets unavailable
```

Example:

```text
Coolie -> UNAVAILABLE
Available Coolie -> AVAILABLE
```

Why we added this:

Before automating a real booking website, we needed to prove that the backend flow works end to end.

Interview explanation:

> I added a fake checker as a test double. This helped validate the scheduler, database updates, status transitions, and check logging without depending on a real website or browser automation.

## 6. Scheduler Flow Updated

File:

```text
scheduler/TrackingCheckScheduler.java
```

Before Milestone 2:

- Scheduler fetched active records.
- It updated `lastCheckedAt`.
- It logged the count.

After Milestone 2:

- Scheduler calls `MovieTrackingService.checkActiveTrackings()`.
- The service fetches all `ACTIVE` records.
- Each active record is checked using `TicketAvailabilityChecker`.
- The result is stored in both the tracking record and check log table.

Current scheduler interval:

```text
60 seconds
```

Configured by:

```text
TRACKING_CHECK_FIXED_RATE_MS
```

## 7. Tracking Status Behavior

The scheduler only checks records with status:

```text
ACTIVE
```

If tickets are unavailable:

- Status remains `ACTIVE`.
- `lastCheckedAt` is updated.
- `lastError` is cleared.
- A check log is saved with status `UNAVAILABLE`.

If tickets are available:

- Status changes to `FOUND`.
- `bookingUrl` is saved.
- `lastCheckedAt` is updated.
- `lastError` is cleared.
- A check log is saved with status `AVAILABLE`.

If the checker fails:

- Status remains unchanged.
- `lastCheckedAt` is updated.
- `lastError` is saved.
- A check log is saved with status `FAILED`.

Interview explanation:

> I designed the scheduler to check only active records. Once tickets are found, the tracking status changes to `FOUND`, so it is not repeatedly checked. This avoids duplicate processing and prepares the system for future notification handling.

## 8. TrackingCheckLog Entity

File:

```text
entity/TrackingCheckLog.java
```

Purpose:

Stores every scheduler check attempt.

Database table:

```text
tracking_check_log
```

Fields:

- `id`
- `tracking`
- `checkedAt`
- `status`
- `bookingUrl`
- `message`
- `errorMessage`

Why this is important:

Without a check log, we would only know the latest state of a tracking record. With a check log, we can see the full monitoring history.

Interview explanation:

> I added a check log table so every scheduler attempt is auditable. This is useful for debugging, showing monitoring history in a future UI, and proving when the system last checked a movie.

## 9. TrackingCheckStatus Enum

File:

```text
enums/TrackingCheckStatus.java
```

Values:

```text
AVAILABLE
UNAVAILABLE
FAILED
```

Purpose:

Represents the result of one scheduler check attempt.

This is separate from `TrackingStatus`.

Difference:

```text
TrackingStatus      -> current lifecycle state of the tracking record
TrackingCheckStatus -> result of one individual check attempt
```

Example:

A tracking can stay `ACTIVE`, while many check logs show `UNAVAILABLE`.

## 10. Check Log Repository

File:

```text
repository/TrackingCheckLogRepository.java
```

Responsibilities:

- Save check log records.
- Fetch logs for a specific tracking record.
- Delete logs when a tracking record is deleted.

Important methods:

```java
List<TrackingCheckLog> findByTrackingIdOrderByCheckedAtDesc(Long trackingId);
void deleteByTrackingId(Long trackingId);
```

## 11. Check Log Service

File:

```text
service/TrackingCheckLogService.java
```

Responsibilities:

- Return all check logs.
- Return check logs for one tracking record.
- Validate that the tracking record exists before returning logs.

Why this service exists:

It keeps check-log business rules out of the controller.

## 12. Check Log Controller

File:

```text
controller/TrackingCheckLogController.java
```

New endpoints:

```text
GET /api/checks
GET /api/trackings/{trackingId}/checks
```

Purpose:

Expose scheduler check history through REST APIs.

Tested examples:

```text
GET http://localhost:8080/api/checks
GET http://localhost:8080/api/trackings/2/checks
```

## 13. Delete Flow Updated

After adding check logs, a tracking record can have child rows in:

```text
tracking_check_log
notification_log
```

So before deleting a tracking record, the service now deletes related child logs first.

Why this matters:

If child rows exist, deleting the parent tracking record can cause foreign-key constraint errors.

Interview explanation:

> Since check logs reference movie tracking records, I updated the delete flow to remove child log records before deleting the parent tracking record. This prevents foreign-key constraint issues during development.

## 14. APIs Tested

Tested successfully:

```text
GET /api/checks
GET /api/trackings/{id}/checks
GET /api/trackings
```

Observed behavior:

For movie name:

```text
Coolie
```

The fake checker creates repeated logs:

```text
UNAVAILABLE
```

For movie name:

```text
Available Coolie
```

The fake checker marks the record:

```text
FOUND
```

And saves:

```text
AVAILABLE
```

with a fake booking URL.

## 15. Example Check Log Response

```json
{
  "id": 1,
  "trackingId": 2,
  "checkedAt": "2026-06-22T18:16:06.383738",
  "status": "UNAVAILABLE",
  "bookingUrl": null,
  "message": "Fake checker did not find tickets for Coolie",
  "errorMessage": null
}
```

## 16. Key Design Decisions

### Fake checker before Playwright

We tested the scheduler and database flow before introducing browser automation complexity.

### Interface-based checker design

The scheduler depends on an interface, not a concrete Playwright implementation.

### Persistent check history

Every check attempt is stored in the database so the system can be audited and debugged.

### Check logs separate from tracking records

The tracking record stores the latest state, while check logs store historical attempts.

### Stop checking after FOUND

Once tickets are found, the record changes from `ACTIVE` to `FOUND`, so it is not checked again.

## 17. Interview Summary

Short explanation:

> In Milestone 2, I enhanced the scheduler so it performs a real monitoring cycle. I introduced a `TicketAvailabilityChecker` interface and a fake implementation to simulate ticket availability. The scheduler now checks active tracking records, updates their status, stores booking URLs when found, handles errors, and saves every attempt in a `tracking_check_log` table.

Detailed explanation:

> I wanted to prove the monitoring workflow before adding Playwright. So I created a fake checker that marks a movie as available when the name contains the word `available`. This allowed me to test status transitions from `ACTIVE` to `FOUND`, update `lastCheckedAt`, save `lastError` on failures, and persist every check attempt. I also exposed APIs to fetch all check logs or logs for a specific tracking record. This gives the backend an auditable monitoring history and prepares it for real browser-based ticket detection in the next milestone.

## 18. What Comes Next

Next milestone:

```text
Milestone 3 - Ticket Detection With Playwright
```

Planned work:

- Add Playwright Java dependency.
- Create a real Playwright-based checker implementation.
- Open the booking website.
- Search by movie name and location.
- Detect availability.
- Return real booking URLs/results through `TicketAvailabilityResult`.
- Keep the scheduler/service flow unchanged.
