# Interview Preparation: Milestone 6 (Frontend Dashboard)

This document provides a detailed overview of the design patterns, architectural choices, and technical implementations completed during **Milestone 6: Frontend Dashboard**. Use this guide to prepare for technical interviews.

---

## 1. Milestone Overview & Objectives
The goal of Milestone 6 was to build a user-facing Web Dashboard to manage ticket monitoring preferences and inspect system logs, shifting management from command-line Curl requests to an intuitive graphical interface.

### Key Features Implemented
1.  **Angular Workspace**: Scaffolded a modern client-side rendered (CSR) Angular workspace.
2.  **API Integration Services**: Implemented service classes with Angular `HttpClient` using the state-of-the-art `inject`-based dependency injection pattern.
3.  **Real-Time Dashboard GUI**: Built a card grid showing movies, active statuses, configured locations, and provider badges, with floating action buttons to pause, resume, cancel, or delete records.
4.  **CORS Integration**: Enabled Cross-Origin Resource Sharing on the Spring Boot backend to permit traffic from port `4200` to port `8080/8081`.
5.  **Audit Logs Terminal**: Rendered side-by-side tabs listing system checks and Telegram log alerts in reverse chronological order.

---

## 2. Architectural Design Decisions

### Why Angular for the Frontend?
*   **Structured Ecosystem**: Angular provides a batteries-included framework with built-in routing, forms validation, and client services, avoiding dependency bloat.
*   **Service-Driven Architecture**: Separation of concerns is enforced natively; component logic only consumes data, while service files (`MovieTrackingService`, `AuditLogService`) manage data fetching and API communication.

### Standalone Components & Config
*   We utilized Angular 18/19 Standalone Components, registering the `provideHttpClient()` configuration globally within `app.config.ts`. This simplifies boilerplate by avoiding heavy `@NgModule` definitions.

### CORS Security (Spring Boot Side)
*   **Problem**: By default, web browsers block web pages from sending REST queries to a domain/port different from their own (e.g. from localhost:4200 to localhost:8080).
*   **Solution**: Implemented `CorsConfig.java` using Spring’s `WebMvcConfigurer` to mapping `/api/**` endpoints, allowing CORS headers, specific origins, and the critical HTTP methods (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`).

---

## 3. High-Frequency Interview Q&A

### Q1: What is CORS and how did you configure it in Spring Boot?
**Answer**: CORS (Cross-Origin Resource Sharing) is a security mechanism enforced by web browsers to restrict script-initiated HTTP requests from one domain/origin to another. Since our Angular app runs on `localhost:4200` and Spring Boot runs on `localhost:8080`, browsers require explicit CORS headers from the server to accept responses.
We configured this in Spring Boot by creating a `@Configuration` bean implementing `WebMvcConfigurer`:
```java
@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
    }
}
```
This adds the `Access-Control-Allow-Origin` headers to the backend REST responses, allowing the browser to read the data.

### Q2: How did you implement soft cancellation vs. hard deletion in this project?
**Answer**: 
*   **Soft Cancellation (`/cancel` PATCH)**: Updates the tracking record’s state to `CANCELLED` but leaves the database row intact. This preserves checked and Telegram alert history logs for auditing.
*   **Hard Deletion (`/delete` DELETE)**: Completely purges the record and its logs. In `MovieTrackingService.java`, since logs (`TrackingCheckLog`, `NotificationLog`) maintain foreign key constraints referencing `MovieTracking`, we first perform manual cascading deletions:
    ```java
    @Transactional
    public void delete(Long id) {
        MovieTracking tracking = findEntity(id);
        trackingCheckLogRepository.deleteByTrackingId(id);
        notificationLogRepository.deleteByTrackingId(id);
        movieTrackingRepository.delete(tracking);
    }
    ```
    To avoid transient database states or transaction ordering issues, we annotated the repository deletion methods with `@Modifying` and `@Transactional` to flush query modifications immediately.

### Q3: Why did you use `grid-auto-flow: column` instead of a hardcoded columns count for card actions?
**Answer**: Using a hardcoded layout like `grid-template-columns: repeat(5, 1fr)` fails when elements are conditionally rendered via `*ngIf`. For instance, when a card transitions from `ACTIVE` to `FOUND`, the number of actions reduces from 4 to 2 (hiding Pause and Cancel). If the columns are fixed at 5, the layout leaves blank grid columns on the right, shifting buttons and causing misaligned click areas.
By changing the style to:
```css
.card-actions {
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: 1fr;
}
```
the browser dynamically sizes columns to distribute exactly `100%` width equally among the currently visible buttons. This ensures the buttons are always large, touch-friendly, and properly aligned.

### Q4: How did you handle browser focus conflicts when running headful scrapers alongside a web dashboard?
**Answer**: When running Playwright in **headful mode** (with `--app.playwright.headless=false` activated), a physical Chromium browser window launches on the host system every time the ticket checking scheduler fires (e.g. every 30 seconds). 
This launches an OS window that steals focus from the user's active browser dashboard window. In standard web browsers (like Chrome/Firefox), whenever the tab loses window focus, browser security policies automatically cancel and dismiss any active native dialogs (like `window.confirm()` or `window.alert()`). This caused the delete and cancel confirmation popups to vanish immediately before the user could click "OK".
We resolved this by:
1. Recommending running Playwright in **headless mode** (default) for background processing.
2. Replacing the native browser `confirm()` popups with **inline HTML confirmation actions** that do not depend on browser window focus.

### Q5: How did you implement an inline HTML confirmation system in Angular?
**Answer**: Instead of invoking the blocking `confirm()` browser API, we introduced state-tracking signals in the Angular component:
```typescript
pendingCancelId = signal<number | null>(null);
pendingDeleteId = signal<number | null>(null);
```
In the template, we check these signals to conditionally swap the standard button row with inline confirmation buttons:
```html
<ng-container *ngIf="pendingDeleteId() === t.id">
  <span class="confirm-text danger">Purge record?</span>
  <button (click)="deleteTracking(t.id)">Delete</button>
  <button (click)="clearConfirmations()">No</button>
</ng-container>
```
This is fully responsive, styled directly with our CSS system, is immune to browser focus stealing, and prevents any accidental actions.

