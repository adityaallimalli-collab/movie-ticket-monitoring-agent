package com.adity.movietickets.exception;

public class TrackingNotFoundException extends RuntimeException {

    public TrackingNotFoundException(Long id) {
        super("Movie tracking " + id + " was not found.");
    }
}
