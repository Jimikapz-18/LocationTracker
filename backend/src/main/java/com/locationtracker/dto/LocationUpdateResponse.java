package com.locationtracker.dto;

import java.time.Instant;

/** Pushed to friends on {@code /user/queue/locations}; same shape as the old SignalR message. */
public record LocationUpdateResponse(String userId, String userName, Coordinate coordinate, Instant lastUpdated) {
}
