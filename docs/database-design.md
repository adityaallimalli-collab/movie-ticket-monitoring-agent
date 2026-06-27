# Database Design

Initial schema for the MVP.

## users

Stores user profile and Telegram chat information.

| Column | Type | Notes |
| --- | --- | --- |
| id | BIGINT | Primary key |
| name | VARCHAR | User name |
| email | VARCHAR | Unique email |
| telegram_chat_id | VARCHAR | Telegram recipient chat ID |
| created_at | DATETIME | Creation timestamp |
| updated_at | DATETIME | Update timestamp |

## movie_tracking

Stores one movie monitoring preference.

| Column | Type | Notes |
| --- | --- | --- |
| id | BIGINT | Primary key |
| user_id | BIGINT | FK to users |
| movie_name | VARCHAR | Movie to track |
| location | VARCHAR | City or location |
| ticket_provider | VARCHAR | BOOKMYSHOW, DISTRICT |
| preferred_theatre | VARCHAR | Optional preferred theatre |
| preferred_show_time | VARCHAR | Optional show time preference |
| preferred_seats | VARCHAR | Optional comma-separated seats |
| status | VARCHAR | ACTIVE, PAUSED, FOUND, CANCELLED |
| booking_url | TEXT | Last useful booking URL |
| last_checked_at | DATETIME | Last scheduler check |
| last_error | TEXT | Last automation error |
| created_at | DATETIME | Creation timestamp |
| updated_at | DATETIME | Update timestamp |

## notification_log

Stores alerts sent to the user.

| Column | Type | Notes |
| --- | --- | --- |
| id | BIGINT | Primary key |
| tracking_id | BIGINT | FK to movie_tracking |
| message | TEXT | Notification text |
| channel | VARCHAR | TELEGRAM, EMAIL later |
| sent_at | DATETIME | Sent timestamp |
| status | VARCHAR | SENT, FAILED |

## tracking_check_log

Stores every scheduler check attempt for a tracking record.

| Column | Type | Notes |
| --- | --- | --- |
| id | BIGINT | Primary key |
| tracking_id | BIGINT | FK to movie_tracking |
| checked_at | DATETIME | Time of check attempt |
| status | VARCHAR | AVAILABLE, UNAVAILABLE, FAILED |
| booking_url | TEXT | Booking URL if available |
| message | TEXT | Human-readable result message |
| error_message | TEXT | Error details if the check failed |

