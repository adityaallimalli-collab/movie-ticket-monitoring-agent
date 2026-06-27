# Milestone 1 - Backend Foundation

## 1. Milestone Goal

The goal of Milestone 1 was to convert the project from planning notes into a working backend application.

By the end of this milestone, the backend should be able to:

- Start as a Spring Boot application.
- Connect to MySQL.
- Store movie tracking preferences.
- Expose REST APIs for tracking records.
- Expose REST APIs for notification history.
- Run a scheduled background job that reads active tracking records.

This milestone does not include real ticket website automation or Telegram notifications yet. Those are planned for later milestones.

## 2. What We Built

### Spring Boot Backend

We created a Maven-based Spring Boot backend inside the `backend/` folder.

Main application class:

```text
backend/src/main/java/com/adity/movietickets/MovieTicketMonitoringAgentApplication.java
```

This class starts the application and enables scheduling using:

```java
@EnableScheduling
@SpringBootApplication
```

`@SpringBootApplication` starts the Spring Boot application.

`@EnableScheduling` allows scheduled background jobs to run.

### MySQL Configuration

We added database configuration in:

```text
backend/src/main/resources/application.yml
```

The backend is configured to connect to MySQL using environment-friendly values:

```text
DB_URL
DB_USERNAME
DB_PASSWORD
```

If these are not provided, the app uses local defaults.

During early development, we use:

```yaml
spring.jpa.hibernate.ddl-auto: update
```

This lets Hibernate create/update tables automatically from the JPA entities.

Interview explanation:

> In the early development phase, I used Hibernate auto-DDL to move quickly while designing the entities. Later, for production readiness, I would replace this with versioned migrations using Flyway or Liquibase.

## 3. Package Structure

We reorganized the backend into a layered package structure:

```text
com.adity.movietickets
  controller/   REST API controllers
  dto/          Request and response objects
  entity/       JPA database entities
  enums/        Enum types
  exception/    Custom exceptions and API exception handling
  repository/   Spring Data JPA repositories
  scheduler/    Scheduled background jobs
  service/      Business logic
```

Why this structure?

- `controller` handles HTTP requests and responses.
- `service` contains business logic.
- `repository` talks to the database.
- `entity` represents database tables.
- `dto` separates API input/output from database entities.
- `exception` centralizes error handling.
- `scheduler` contains background jobs.

Interview explanation:

> I used a layered package structure because it keeps responsibilities clear. Controllers do not directly access the database. They call services, and services use repositories. This makes the application easier to test, maintain, and extend.

## 4. Entities Created

### User Entity

File:

```text
entity/User.java
```

Purpose:

Stores user information and Telegram chat details.

Important fields:

- `id`
- `name`
- `email`
- `telegramChatId`
- `createdAt`
- `updatedAt`

This entity is prepared for future notification support.

### MovieTracking Entity

File:

```text
entity/MovieTracking.java
```

Purpose:

Stores one movie monitoring preference.

Important fields:

- `id`
- `movieName`
- `location`
- `preferredTheatre`
- `preferredShowTime`
- `preferredSeats`
- `status`
- `bookingUrl`
- `lastCheckedAt`
- `lastError`
- `createdAt`
- `updatedAt`

This is the main table for the project.

### NotificationLog Entity

File:

```text
entity/NotificationLog.java
```

Purpose:

Stores notification attempts sent to the user.

Important fields:

- `id`
- `tracking`
- `message`
- `channel`
- `sentAt`
- `status`

This will be used more deeply when Telegram notifications are implemented.

## 5. Enums Created

### TrackingStatus

File:

```text
enums/TrackingStatus.java
```

Values:

```text
ACTIVE
PAUSED
FOUND
CANCELLED
```

Purpose:

Tracks the lifecycle of a movie monitoring record.

### NotificationChannel

File:

```text
enums/NotificationChannel.java
```

Values:

```text
TELEGRAM
```

Purpose:

Identifies how a notification was sent.

### NotificationStatus

File:

```text
enums/NotificationStatus.java
```

Values:

```text
SENT
FAILED
```

Purpose:

Stores whether a notification attempt succeeded or failed.

## 6. Repositories Created

Repositories are Spring Data JPA interfaces used to perform database operations.

Created repositories:

```text
repository/UserRepository.java
repository/MovieTrackingRepository.java
repository/NotificationLogRepository.java
```

Important custom repository methods:

```java
List<MovieTracking> findByStatus(TrackingStatus status);
```

Used by the scheduler to fetch active tracking records.

```java
List<NotificationLog> findByTrackingIdOrderBySentAtDesc(Long trackingId);
```

Used to show notification history for one tracking record.

Interview explanation:

> I used Spring Data JPA repositories to avoid boilerplate CRUD queries. For project-specific needs, I added derived query methods like `findByStatus`, which Spring automatically converts into SQL based on method naming conventions.

## 7. DTOs Created

DTO means Data Transfer Object.

DTOs created:

```text
dto/MovieTrackingRequest.java
dto/MovieTrackingResponse.java
dto/NotificationLogResponse.java
```

Why use DTOs?

- Avoid exposing database entities directly through the API.
- Control exactly what fields are accepted from users.
- Keep request and response formats stable even if entity structure changes.
- Add validation to incoming requests.

`MovieTrackingRequest` uses validation:

```java
@NotBlank String movieName
@NotBlank String location
```

This means movie name and location are required.

Interview explanation:

> I used DTOs so my API contract is separated from my persistence model. This is useful because database entities may change internally, but API consumers should not be affected unnecessarily.

## 8. Services Created

### MovieTrackingService

File:

```text
service/MovieTrackingService.java
```

Responsibilities:

- Create tracking records.
- List all tracking records.
- Fetch one tracking record.
- Update tracking preferences.
- Pause tracking.
- Resume tracking.
- Delete tracking.
- Update active records during scheduler checks.

Important point:

The service layer contains business logic. Controllers delegate work to services.

### NotificationLogService

File:

```text
service/NotificationLogService.java
```

Responsibilities:

- Fetch all notification logs.
- Fetch notification logs for a specific tracking record.
- Validate that the tracking record exists before reading its notification logs.

Interview explanation:

> The service layer is where I keep business rules. For example, the controller does not decide how to pause a tracking record. It simply calls the service, and the service updates the status.

## 9. Controllers Created

### HomeController

File:

```text
controller/HomeController.java
```

Endpoint:

```text
GET /
```

Purpose:

Provides a simple running/status response instead of showing Spring Boot's Whitelabel Error Page.

### MovieTrackingController

File:

```text
controller/MovieTrackingController.java
```

Endpoints:

```text
GET    /api/trackings
POST   /api/trackings
GET    /api/trackings/{id}
PUT    /api/trackings/{id}
PATCH  /api/trackings/{id}/pause
PATCH  /api/trackings/{id}/resume
DELETE /api/trackings/{id}
```

Purpose:

Provides CRUD and status-management APIs for movie tracking records.

### NotificationLogController

File:

```text
controller/NotificationLogController.java
```

Endpoints:

```text
GET /api/notifications
GET /api/trackings/{trackingId}/notifications
```

Purpose:

Provides APIs to view notification history.

## 10. Exception Handling

Files:

```text
exception/TrackingNotFoundException.java
exception/ApiExceptionHandler.java
```

`TrackingNotFoundException` represents the business error:

```text
Requested tracking record does not exist.
```

`ApiExceptionHandler` converts exceptions into proper HTTP responses.

Examples:

- Missing tracking record returns `404 Not Found`.
- Invalid request body returns `400 Bad Request`.

Interview explanation:

> I added centralized exception handling using `@RestControllerAdvice`. This keeps error response logic out of controllers and gives the API consistent error responses.

## 11. Scheduler Foundation

File:

```text
scheduler/TrackingCheckScheduler.java
```

Purpose:

Runs periodically and checks active tracking records.

Current behavior:

- Reads all records with status `ACTIVE`.
- Updates their `lastCheckedAt`.
- Clears previous `lastError`.
- Logs how many active records were checked.

The interval is configured in `application.yml`:

```text
TRACKING_CHECK_FIXED_RATE_MS
```

Default:

```text
60000 milliseconds
```

That means the scheduler runs every 60 seconds.

Interview explanation:

> In Milestone 1, the scheduler does not yet check the real ticket website. It only proves that the background processing flow can find active records and update check metadata. The real checker will be added in the next milestone.

## 12. APIs Tested

The APIs were tested using Postman.

Tested successfully:

```text
GET  /
GET  /api/trackings
POST /api/trackings
GET  /api/trackings/{id}
PUT  /api/trackings/{id}
PATCH /api/trackings/{id}/pause
PATCH /api/trackings/{id}/resume
DELETE /api/trackings/{id}
GET /api/notifications
GET /api/trackings/{id}/notifications
```

Important learning:

When a record is deleted, MySQL does not automatically reuse the old ID. So if record `1` is deleted, the next record may be `2`. Fetching `/api/trackings/1` after deletion correctly returns `404`.

## 13. Example Request Body

Used for create and update APIs:

```json
{
  "movieName": "Coolie",
  "location": "Vijayawada",
  "preferredTheatre": "PVP",
  "preferredShowTime": "Evening",
  "preferredSeats": "F7,F8"
}
```

## 14. Key Design Decisions

### Backend-first approach

We started with the backend before building the frontend because the main complexity is monitoring, persistence, scheduling, and notification logic.

### Layered architecture

We separated controllers, services, repositories, entities, DTOs, enums, exceptions, and schedulers.

This makes the project easier to understand and explain.

### DTOs instead of exposing entities

The API uses request and response DTOs instead of directly exposing JPA entities.

This gives better control over the API contract.

### Manual booking only

The application will detect availability and notify the user, but login, OTP, payment, and final booking remain manual.

This reduces security risk and avoids fragile automation around sensitive flows.

### Scheduler before Playwright

We created the scheduler foundation first before adding Playwright.

This lets us test the backend monitoring flow step by step.

## 15. Interview Summary

Short explanation:

> In Milestone 1, I built the backend foundation for a movie ticket monitoring system using Spring Boot, Spring Data JPA, and MySQL. I created entities for users, movie tracking preferences, and notification logs. I exposed REST APIs to create, update, pause, resume, delete, and view tracking records. I also added notification history APIs and a scheduled job that periodically reads active tracking records. The project follows a layered architecture with controllers, services, repositories, DTOs, entities, enums, exceptions, and schedulers separated into clear packages.

More detailed explanation:

> The first milestone focused on building a clean backend base before adding automation. The user can create tracking preferences through REST APIs, and these are stored in MySQL using JPA. The scheduler runs every 60 seconds and currently updates the `lastCheckedAt` field for active records. This proves that the background monitoring flow works. I also added centralized exception handling so missing records return 404 and validation errors return 400. This foundation prepares the project for the next milestone, where the scheduler will call a ticket availability checker.

## 16. What Comes Next

Next milestone:

```text
Milestone 2 - Scheduler and Check Logging
```

Planned work:

- Add `TicketAvailabilityChecker` interface.
- Add fake checker implementation for safe testing.
- Update scheduler to call checker for each active record.
- Store check results and errors.
- Prepare structure for Playwright-based checking in Milestone 3.
