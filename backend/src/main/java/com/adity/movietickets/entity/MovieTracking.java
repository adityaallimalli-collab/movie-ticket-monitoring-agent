package com.adity.movietickets.entity;

import com.adity.movietickets.enums.TicketProvider;
import com.adity.movietickets.enums.TrackingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "movie_tracking")
public class MovieTracking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "movie_name", nullable = false)
    private String movieName;

    @Column(nullable = false)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(name = "ticket_provider")
    private TicketProvider ticketProvider = TicketProvider.BOOKMYSHOW;

    @Column(name = "preferred_theatre")
    private String preferredTheatre;

    @Column(name = "preferred_show_time")
    private String preferredShowTime;

    @Column(name = "preferred_seats")
    private String preferredSeats;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TrackingStatus status = TrackingStatus.ACTIVE;

    @Column(name = "booking_url", columnDefinition = "TEXT")
    private String bookingUrl;

    @Column(name = "last_checked_at")
    private LocalDateTime lastCheckedAt;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "check_interval_seconds", nullable = false)
    private Integer checkIntervalSeconds = 300;

    @Column(name = "consecutive_failures", nullable = false)
    private Integer consecutiveFailures = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
        if (ticketProvider == null) {
            ticketProvider = TicketProvider.BOOKMYSHOW;
        }
        if (checkIntervalSeconds == null) {
            checkIntervalSeconds = 300;
        }
        if (consecutiveFailures == null) {
            consecutiveFailures = 0;
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = LocalDateTime.now();
        if (ticketProvider == null) {
            ticketProvider = TicketProvider.BOOKMYSHOW;
        }
        if (checkIntervalSeconds == null) {
            checkIntervalSeconds = 300;
        }
        if (consecutiveFailures == null) {
            consecutiveFailures = 0;
        }
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getMovieName() {
        return movieName;
    }

    public void setMovieName(String movieName) {
        this.movieName = movieName;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public TicketProvider getTicketProvider() {
        return ticketProvider;
    }

    public void setTicketProvider(TicketProvider ticketProvider) {
        this.ticketProvider = ticketProvider;
    }

    public String getPreferredTheatre() {
        return preferredTheatre;
    }

    public void setPreferredTheatre(String preferredTheatre) {
        this.preferredTheatre = preferredTheatre;
    }

    public String getPreferredShowTime() {
        return preferredShowTime;
    }

    public void setPreferredShowTime(String preferredShowTime) {
        this.preferredShowTime = preferredShowTime;
    }

    public String getPreferredSeats() {
        return preferredSeats;
    }

    public void setPreferredSeats(String preferredSeats) {
        this.preferredSeats = preferredSeats;
    }

    public TrackingStatus getStatus() {
        return status;
    }

    public void setStatus(TrackingStatus status) {
        this.status = status;
    }

    public String getBookingUrl() {
        return bookingUrl;
    }

    public void setBookingUrl(String bookingUrl) {
        this.bookingUrl = bookingUrl;
    }

    public LocalDateTime getLastCheckedAt() {
        return lastCheckedAt;
    }

    public void setLastCheckedAt(LocalDateTime lastCheckedAt) {
        this.lastCheckedAt = lastCheckedAt;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public Integer getCheckIntervalSeconds() {
        return checkIntervalSeconds;
    }

    public void setCheckIntervalSeconds(Integer checkIntervalSeconds) {
        this.checkIntervalSeconds = checkIntervalSeconds;
    }

    public Integer getConsecutiveFailures() {
        return consecutiveFailures;
    }

    public void setConsecutiveFailures(Integer consecutiveFailures) {
        this.consecutiveFailures = consecutiveFailures;
    }


}

