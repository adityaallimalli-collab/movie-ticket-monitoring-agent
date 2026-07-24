# Milestone 8: AI Layer (Natural Language Tracking Creation)

## Overview

Milestone 8 introduces an AI-powered Natural Language Parsing layer to the Movie Ticket Monitoring Agent. Users can describe complex ticket tracking requests in plain English (e.g. *"Track Coolie in Vijayawada, evening show at PVP Square, check every 5 minutes"*). The AI service extracts structured attributes (`MovieTrackingRequest`) and creates tracking entries instantaneously without requiring manual multi-field form entries.

---

## Technical Accomplishments

### 1. Dual Mode AI Parsing Architecture (`AiTrackingParserService`)

- **LLM Mode**: Integrates with external LLM APIs (e.g., Google Gemini REST API) when `GEMINI_API_KEY` is provided in application environment configuration.
- **Rule-Based NLP Engine (Zero-Dependency Fallback)**: Operates out-of-the-box when no external API key is configured. Uses an intelligent token-reduction pipeline to extract:
  - `ticketProvider`: Parses `BookMyShow` vs `District`.
  - `checkIntervalSeconds`: Parses time expressions like `every 5 minutes`, `every 60s` to integer seconds.
  - `preferredShowTime`: Parses specific time formats (`6:30 PM`) or general periods (`Morning`, `Evening`, `Night`).
  - `preferredSeats`: Parses seat location preferences (`Middle Row`, `Balcony`, `Recliner`).
  - `preferredTheatre`: Extracts venue names (`PVP Square`, `Inox G3`, `PVR`, `Cinepolis`).
  - `location`: Extracts city/target location (`Vijayawada`, `Vizag`, `Hyderabad`).
  - `movieName`: Cleans remaining tokens to isolate the core movie title (`Coolie`, `Pushpa 2`, `Gladiator 2`).

### 2. REST Controller & Service Integration

- Added `AiPromptRequest` DTO containing the user's natural language input string.
- Added API endpoints:
  - `POST /api/trackings/ai-parse`: Returns parsed preview of `MovieTrackingRequest`.
  - `POST /api/trackings/ai-create`: Parses prompt and saves tracking record in one transaction.

### 3. Frontend ✨ AI Quick Add Bar (Angular)

- Added a glowing **AI Quick Add Bar** in the dashboard header ([app.html](file:///c:/Users/adity/Documents/Codex/projects/movie-ticket-monitoring-agent/frontend/src/app/app.html)).
- Integrated instant creation via enter key press or clicking **✨ Add with AI**.
- Triggers success toast notification with extracted details and auto-refreshes active tracking cards.

---

## Architecture Diagram

```text
Natural Language Input (Dashboard Prompt Bar / REST API)
  │ "Track Coolie in Vijayawada, evening show at PVP Square, check every 5 minutes"
  ▼
MovieTrackingController (POST /api/trackings/ai-create)
  │
  ▼
MovieTrackingService -> AiTrackingParserService
  │
  ├─► Mode 1: External LLM API (Gemini REST API if GEMINI_API_KEY is present)
  └─► Mode 2: Deterministic Rule NLP Token Reduction Engine (Default Fallback)
  │
  ▼
Extracted MovieTrackingRequest (movieName: "Coolie", location: "Vijayawada", theatre: "Pvp Square", showTime: "Evening", interval: 300)
  │
  ▼
MovieTracking Entity (MySQL DB - ACTIVE Status)
  │
  ▼
Scheduled Check Engine + Angular Dashboard Update
```

---

## Interview Preparation Q&A

### Q1: How do you design an AI feature that remains 100% functional even when external LLM API quotas are exhausted or offline?
**Answer**: We implement a **Strategy & Fallback Pattern**. The `AiTrackingParserService` checks for API credentials. If an external LLM call is unavailable or fails due to network/rate-limiting errors, the system seamlessly falls back to a deterministic, local Regex & Keyword NLP token reduction engine. This guarantees zero downtime and ensures unit tests and local dev environments execute without external API key dependencies.

### Q2: How does the local NLP token reduction pipeline prevent false positive entity matches?
**Answer**: The parser processes text through sequential token extraction:
1. First, strict tokens with explicit syntactical markers are removed (e.g. `check every X mins` for interval, time formats like `6:30 PM`, explicit seat keywords like `balcony`).
2. Next, venue prepositions (`at/in <Theatre>`) are isolated against known venue keywords (`PVP`, `Inox`, `PVR`, `Cinepolis`).
3. Preposition-based location clauses (`in/for <City>`) are extracted from remaining text.
4. Finally, action verbs (`track`, `monitor`) and noise words are stripped, leaving the core movie title cleanly isolated.
