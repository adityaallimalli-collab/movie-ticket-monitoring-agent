# Movie Ticket Monitoring Agent

An automated movie ticket monitoring and notification system.

Version 1 focuses on detecting ticket availability and notifying the user. AI-assisted natural language tracking will be added later after the core monitoring workflow is stable.

## MVP Scope

- Add movie tracking preferences.
- Store preferences in MySQL.
- Run a scheduled checker for active tracking records.
- Use Playwright Java to inspect ticket availability.
- Send Telegram notifications when tickets open.
- Keep a notification history.

## Future Scope

- Preferred theatre and show filtering.
- Seat selection and fallback seat strategy.
- Angular dashboard.
- Spring AI support for natural language preferences.
- Deployment with Docker.

## Planned Tech Stack

- Backend: Java 21, Spring Boot, Spring Data JPA, MySQL
- Automation: Playwright Java
- Frontend: Angular
- Notifications: Telegram Bot API
- AI later: Spring AI

## Folder Structure

```text
movie-ticket-monitoring-agent/
  backend/      Spring Boot backend
  frontend/     Angular frontend
  database/     SQL scripts and schema notes
  docs/         Planning and architecture documents
  scripts/      Helper scripts
```

## First Build Target

Create the backend foundation:

1. Spring Boot project setup.
2. MySQL connection.
3. Movie tracking entity.
4. REST APIs to add and view tracking preferences.
5. Basic scheduler that logs active tracking records.

## Backend Dev Setup

The backend is a Maven/Spring Boot app in `backend/`.

Required local tools:

- Java 21+
- Maven
- MySQL

Default database configuration:

```text
DB_URL=jdbc:mysql://localhost:3306/movie_ticket_monitoring?createDatabaseIfNotExist=true
DB_USERNAME=root
DB_PASSWORD=
```

Run from the `backend/` folder:

```bash
mvn spring-boot:run
```

Run tests:

```bash
mvn test
```

## Backend Package Structure

```text
com.adity.movietickets
  checker/      Ticket availability checking abstraction
  controller/   REST API controllers
  dto/          Request and response models
  entity/       JPA database entities
  enums/        Shared enum types
  exception/    Custom exceptions and API exception handling
  repository/   Spring Data JPA repositories
  scheduler/    Scheduled background jobs
  service/      Business logic
```



## Ticket Provider Examples

Use `ticketProvider` when creating or updating a tracking record:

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

Supported providers:

```text
BOOKMYSHOW
DISTRICT
```

Playwright configuration:

```text
PLAYWRIGHT_HEADLESS=true
PLAYWRIGHT_TIMEOUT_MS=15000
```
