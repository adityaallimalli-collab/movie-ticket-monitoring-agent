# Milestone 4 - Telegram Notifications

## 1. Milestone Goal

The goal of Milestone 4 was to implement a robust notification system that triggers real-time alerts when the monitoring scheduler detects movie ticket availability. 

By the end of this milestone, the backend is able to:
- Load Telegram API credentials securely from a local `.env` configuration file automatically upon boot.
- Format a user-friendly HTML message with details of the movie, location, ticket provider, and a clickable direct booking link.
- Integrate with the Telegram Bot API using Spring Boot 3's new `RestClient`.
- Log the outcome (`SENT` or `FAILED`) of every notification event in a new database table `notification_log` for history audits.
- Isolate external network or integration failures so they do not crash the scheduled monitoring cycle.
- Verify the integration end-to-end with unit tests using mock servers and isolated mocks.

---

## 2. What We Built

### Configuration Layer
We added Telegram configuration mappings to load the Bot Token and Chat ID from system environment properties.

Files:
*   `backend/src/main/resources/application.yml`
*   `backend/src/main/resources/application-test.yml`

Changes:
```yaml
app:
  telegram:
    bot-token: ${TELEGRAM_BOT_TOKEN:}
    chat-id: ${TELEGRAM_CHAT_ID:}
```

Interview explanation:
> I configured the Telegram properties with the default fallback syntax (`${PROPERTY_NAME:}`). This ensures the application starts up normally even if the keys are missing or not yet configured in local development, preventing boot-time dependency failures.

---

### Automated Dotenv Loader
To enhance developer experience, we implemented a custom `.env` file loader on application startup so developers don't have to manually configure environment variables in their shell or IDE.

File:
*   `backend/src/main/java/com/adity/movietickets/MovieTicketMonitoringAgentApplication.java`

Implementation:
```java
private static void loadDotEnv() {
    Path path = Paths.get(".env");
    if (!Files.exists(path)) {
        path = Paths.get("../.env");
    }
    if (Files.exists(path)) {
        try {
            List<String> lines = Files.readAllLines(path);
            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("=", 2);
                if (parts.length == 2) {
                    String key = parts[0].trim();
                    // Strip UTF-8 BOM if present (added by Windows PowerShell)
                    if (key.startsWith("\uFEFF")) {
                        key = key.substring(1);
                    }
                    String value = parts[1].trim();
                    if (value.startsWith("\"") && value.endsWith("\"")) {
                        value = value.substring(1, value.length() - 1);
                    } else if (value.startsWith("'") && value.endsWith("'")) {
                        value = value.substring(1, value.length() - 1);
                    }
                    System.setProperty(key, value);
                }
            }
        } catch (IOException e) {
            // Ignore loading errors
        }
    }
}
```

Why this matters:
PowerShell's `Out-File` writes a hidden Byte Order Mark (BOM) character (`\uFEFF`) by default on Windows. If not handled, this corrupts the first key name as `\uFEFFTELEGRAM_BOT_TOKEN`, causing value injection to fail. Our parser strips this character programmatically.

Interview explanation:
> I wrote a custom `.env` parser that loads key-value pairs directly into Java's system properties on startup. To make it robust across operating systems, it automatically handles Windows/PowerShell Byte Order Marks (BOM), stripping out the `\uFEFF` character so that key names match properly.

---

### Notification Log Entity & Repository
We created a new logging mechanism to store the audit trail of notifications.

Files:
*   `backend/src/main/java/com/adity/movietickets/entity/NotificationLog.java`
*   `backend/src/main/java/com/adity/movietickets/enums/NotificationChannel.java` (values: `TELEGRAM`)
*   `backend/src/main/java/com/adity/movietickets/enums/NotificationStatus.java` (values: `SENT`, `FAILED`)
*   `backend/src/main/java/com/adity/movietickets/repository/NotificationLogRepository.java`

Why this matters:
We must keep an audit trail of alerts. If a user complains they didn't receive an alert, we can check the status and timestamp in `notification_log` to differentiate between a scraping issue, an alert dispatch failure, or a Telegram client issue.

---

### Telegram Notification Service
This service constructs the HTML payload and dispatches the alert to the Telegram Bot API.

File:
*   `backend/src/main/java/com/adity/movietickets/service/TelegramNotificationService.java`

Key logic:
```java
@Service
public class TelegramNotificationService {
    private final NotificationLogRepository notificationLogRepository;
    private final RestClient restClient;
    private final String botToken;
    private final String chatId;

    public TelegramNotificationService(
            NotificationLogRepository notificationLogRepository,
            RestClient.Builder restClientBuilder,
            @Value("${app.telegram.bot-token:}") String botToken,
            @Value("${app.telegram.chat-id:}") String chatId
    ) {
        this.notificationLogRepository = notificationLogRepository;
        this.restClient = restClientBuilder.build();
        this.botToken = botToken;
        this.chatId = chatId;
    }

    @Transactional
    public void sendNotification(MovieTracking tracking, String messageText) {
        NotificationLog logRecord = new NotificationLog();
        logRecord.setTracking(tracking);
        logRecord.setMessage(messageText);
        logRecord.setChannel(NotificationChannel.TELEGRAM);
        logRecord.setSentAt(LocalDateTime.now());

        if (botToken.isBlank() || chatId.isBlank()) {
            logRecord.setStatus(NotificationStatus.FAILED);
            notificationLogRepository.save(logRecord);
            return;
        }

        String url = String.format("https://api.telegram.org/bot%s/sendMessage", botToken);
        Map<String, String> payload = Map.of(
                "chat_id", chatId,
                "text", messageText,
                "parse_mode", "HTML"
        );

        try {
            restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            logRecord.setStatus(NotificationStatus.SENT);
        } catch (RestClientException e) {
            logRecord.setStatus(NotificationStatus.FAILED);
        }
        notificationLogRepository.save(logRecord);
    }
}
```

Interview explanation:
> I used Spring Boot 3's new `RestClient` to implement the external API integration. It offers a clean, synchronous fluent API. To ensure the application is resilient, the notification delivery calls are wrapped in try-catch blocks: if the external API throws an exception or network error, the exception is caught, logged in the DB as `FAILED`, and does not halt the main system scheduler thread.

---

### Service Flow Integration
We modified the core preference service to build rich messages and call the notification service when tickets are available.

File:
*   `backend/src/main/java/com/adity/movietickets/service/MovieTrackingService.java`

Key logic:
```java
private void checkTracking(MovieTracking tracking) {
    TicketAvailabilityResult result = ticketAvailabilityChecker.check(tracking);
    
    // Log the check outcome
    TrackingCheckLog checkLog = new TrackingCheckLog();
    checkLog.setTracking(tracking);
    checkLog.setCheckedAt(LocalDateTime.now());
    checkLog.setStatus(result.isAvailable() ? TicketAvailabilityStatus.AVAILABLE : TicketAvailabilityStatus.UNAVAILABLE);
    checkLog.setDetail(result.getMessage());
    trackingCheckLogRepository.save(checkLog);

    tracking.setLastCheckedAt(LocalDateTime.now());
    
    if (result.isAvailable()) {
        tracking.setStatus(TrackingStatus.FOUND);
        tracking.setBookingUrl(result.getBookingUrl());
        
        // Trigger alert
        String message = buildTelegramMessage(tracking, result.getMessage());
        telegramNotificationService.sendNotification(tracking, message);
    }
    
    movieTrackingRepository.save(tracking);
}
```

Interview explanation:
> Once tickets are detected, we transition the tracking state from `ACTIVE` to `FOUND` before sending the alert. Since the scheduler only queries for `ACTIVE` records, this state change naturally stops further check queries, preventing duplicate alert spams (idempotency).

---

## 3. How We Verified & Tested

### A. Rest Client Slice Tests
We created isolated unit tests for `TelegramNotificationService` using `@RestClientTest`. This loads only the REST client configuration and provides a mock server for outbound HTTP calls.

File:
*   `backend/src/test/java/com/adity/movietickets/service/TelegramNotificationServiceTest.java`

Key assertions:
*   Verified that a mock server request to the Telegram endpoint returns a success status, resulting in a database log with status `SENT`.
*   Verified that a mock server 500 error logs a status of `FAILED` in the database.
*   Verified fallback behavior when credentials are empty.

### B. Business Integration Tests
We wrote mock tests in `MovieTrackingServiceTest` to ensure that service layers trigger alerts and update DB states correctly without hitting any real scraper pages.

File:
*   `backend/src/test/java/com/adity/movietickets/service/MovieTrackingServiceTest.java`

---

## 4. Key Interview Questions & Answers

### Q1: How did you implement external API integration in Spring Boot?
**Answer**: I used Spring Boot 3's `RestClient`. I injected `RestClient.Builder` inside my constructor to build the client instance. This builder-pattern approach is a best practice because it automatically configures default serialization settings and makes it easy to mock outbound HTTP calls during testing using Spring's `MockRestServiceServer`.

### Q2: What happens if the Telegram API goes down? How did you handle that?
**Answer**: The integration is designed with **Failure Isolation**. Outbound API calls are wrapped in `try-catch` blocks catching `RestClientException`. If the Telegram service goes offline or returns an error, the failure is caught, logged in our database audit table `notification_log` as `FAILED`, but **not** thrown back to the scheduler thread. This ensures one failing alert does not stop other active movie trackers from running.

### Q3: How did you handle configuration secrets like tokens?
**Answer**: Secrets are stored in a `.env` file at the root of the project, which is excluded from version control via `.gitignore`. On startup, I implemented a custom `.env` parser that loads these credentials into Java System properties. The values are then cleanly injected into the Spring components using `@Value("${app.telegram.bot-token}")`. This guarantees the secrets are never hardcoded and are easily configurable across development, testing, and production environments.
