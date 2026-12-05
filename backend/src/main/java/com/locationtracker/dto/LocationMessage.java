package com.locationtracker.dto;

/** Position a client publishes to {@code /app/location}. */
public record LocationMessage(double latitude, double longitude) {

    public boolean isValid() {
        return latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180;
    }
}
