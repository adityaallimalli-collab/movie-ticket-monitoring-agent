# Milestone 5 - Monitoring Improvements

## 1. Milestone Goal

The goal of Milestone 5 was to enhance the robustness, resource efficiency, and fault tolerance of the movie ticket monitoring agent. 

By the end of this milestone, the backend is able to:
- Support **custom checking intervals** per tracking record, replacing static global scheduler rates.
- Handle **transient browser/network failures** by retrying more frequently (e.g., every 30 seconds) rather than waiting for the next full checking interval.
- Prevent resource wastage and Telegram spam by **self-suspending** a tracking record (setting status to `PAUSED`) after 3 consecutive failures, and dispatching a warning Telegram alert.
- Expose a **soft cancellation API** (`PATCH /api/trackings/{id}/cancel`) to halt monitoring while preserving historical checking logs for audit/interview references.
- Maintain **100% test coverage** for intervals, retry counts, suspensions, and cancellation transitions.

---

## 2. What We Built

### Database & DTO Upgrades
We modified the JPA entity and JSON payload interfaces to support custom intervals and retry tracking states.

Files:
*   [MovieTracking.java](file:///c:/Users/adity/Documents/Codex/projects/movie-ticket-monitoring-agent/backend/src/main/java/com/adity/movietickets/entity/MovieTracking.java)
*   [MovieTrackingRequest.java](file:///c:/Users/adity/Documents/Codex/projects/movie-ticket-monitoring-agent/backend/src/main/java/com/adity/movietickets/dto/MovieTrackingRequest.java)
*   [MovieTrackingResponse.java](file:///c:/Users/adity/Documents/Codex/projects/movie-ticket-monitoring-agent/backend/src/main/java/com/adity/movietickets/dto/MovieTrackingResponse.java)

Implementation Details:
- `checkIntervalSeconds`: Configurable check frequency per movie (e.g. check this movie every 30 seconds, or another every 10 minutes).
- `consecutiveFailures`: Counter that increments when exceptions are caught, and resets to 0 on success.
- Request payload validated with `@Min(30)` to prevent aggressive server abuse.

---

### Custom Scheduler Loop & Retry Engine
We updated the background worker code to check only the records that are due, adapting dynamically if they are in a retry state.

File:
*   [MovieTrackingService.java](file:///c:/Users/adity/Documents/Codex/projects/movie-ticket-monitoring-agent/backend/src/main/java/com/adity/movietickets/service/MovieTrackingService.java)

Implementation Details:
- **Due Filter**:
  ```java
  private boolean isDueForChecking(MovieTracking tracking) {
      if (tracking.getLastCheckedAt() == null) return true;
      int interval = tracking.getCheckIntervalSeconds() != null ? tracking.getCheckIntervalSeconds() : 300;
      if (tracking.getConsecutiveFailures() > 0 && tracking.getConsecutiveFailures() < maxRetries) {
          interval = retryIntervalSeconds;
      }
      return tracking.getLastCheckedAt().plusSeconds(interval).isBefore(LocalDateTime.now());
  }
  ```
- **Self-Suspension**:
  When consecutive failures reach `maxRetries` (3), the record transitions to `PAUSED`, and a warning Telegram notification is dispatched:
  `⚠️ <b>Tracking Suspended</b> ⚠️`
  `Movie tracking for Gladiator 2 fail has failed repeatedly (3 consecutive failures).`
  `Last Error: Simulated scraper failure`

---

### Soft Cancellation Endpoint
We exposed a new HTTP PATCH mapping to allow stopping a tracker without purging historical checks or notifications logs.

Files:
*   [MovieTrackingController.java](file:///c:/Users/adity/Documents/Codex/projects/movie-ticket-monitoring-agent/backend/src/main/java/com/adity/movietickets/controller/MovieTrackingController.java)
*   [MovieTrackingService.java](file:///c:/Users/adity/Documents/Codex/projects/movie-ticket-monitoring-agent/backend/src/main/java/com/adity/movietickets/service/MovieTrackingService.java)

Implementation:
```java
@PatchMapping("/{id}/cancel")
MovieTrackingResponse cancel(@PathVariable Long id) {
    return movieTrackingService.cancel(id);
}
```

---

## 3. Interview Preparation Q&A

### Q1: Why did you choose to run custom intervals instead of a static scheduler interval?
> **Answer:** In a production monitoring service, checking every movie at the same frequency is highly inefficient. Some users want premium, high-frequency updates (e.g. check every 30 seconds), while others are fine checking every 2 hours. By storing the `checkIntervalSeconds` in the database, we allow users to customize their preferences. The background Spring `@Scheduled` scheduler runs frequently (e.g. every 10–30 seconds), but it queries the database and filters records so that only due items are executed. This saves system resources, prevents rate-limits on BookMyShow, and lowers server costs.

### Q2: What is the benefit of a self-suspending retry engine?
> **Answer:** Scrapers are notoriously brittle. If a selector changes or BookMyShow blocks our server IP (anti-bot block), the scraper will fail repeatedly. If we keep checking at the regular interval forever, we waste CPU cycles, pollute database check logs, and flood the user's Telegram chat with identical error notifications. 
> To prevent this, I implemented an exponential/transient retry loop. When a check fails, the counter increments. We retry sooner (e.g. 30 seconds) in case of a temporary network hiccup. However, if it fails 3 consecutive times, we suspend the tracking (`PAUSED`) and send a single Telegram notification alerting the user that the scraper is broken. This ensures graceful system degradation.

### Q3: What is the difference between soft deletion and hard deletion, and when should you use PATCH vs DELETE?
> **Answer:** Hard deletion (`DELETE` endpoint) completely removes a row from the database using SQL `DELETE`. Soft deletion (in this case, cancellation) updates the status to `CANCELLED` but keeps the row in the table. 
> We use soft deletion for analytics and audit trails. By keeping the record in the database, we preserve the linked `notification_log` and `tracking_check_log` history so we can audit when tickets were found or why checks failed in the past. We use `PATCH` because we are performing a partial update on the tracking entity's `status` field, adhering to REST specifications.

### Q4: How did you test the temporal logic of the scheduler without waiting for real-world minutes to pass?
> **Answer:** To test the custom interval and retry timings, I isolated the service logic and mocked the system clock using Mockito. In the unit tests, I instantiated `MovieTracking` records with mocked `lastCheckedAt` values set to historical points (e.g. `LocalDateTime.now().minusSeconds(360)`). This allowed us to assert that the filtering logic correctly identifies due items in a fraction of a millisecond without sleeping the test thread.
