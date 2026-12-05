package com.locationtracker.model;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** Last known position of a user; one row per user, keyed by the user's id. */
@Entity
@Table(name = "UserLocations")
public class UserLocation {

    @Id
    private UUID userId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "UserId")
    private User user;

    @Column(name = "Latitude", nullable = false)
    private double latitude;

    @Column(name = "Longitude", nullable = false)
    private double longitude;

    @Column(name = "LastUpdated", nullable = false)
    private Instant lastUpdated;

    protected UserLocation() {
        // for JPA
    }

    public UserLocation(User user) {
        this.user = user;
    }

    public void moveTo(double latitude, double longitude, Instant at) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.lastUpdated = at;
    }

    public UUID getUserId() {
        return userId;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public Instant getLastUpdated() {
        return lastUpdated;
    }
}
