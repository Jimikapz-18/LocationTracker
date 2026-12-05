package com.locationtracker.service;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.locationtracker.dto.Coordinate;
import com.locationtracker.dto.LocationUpdateResponse;
import com.locationtracker.model.UserLocation;
import com.locationtracker.repository.UserLocationRepository;
import com.locationtracker.repository.UserRepository;
import com.locationtracker.security.AuthenticatedUser;

@Service
public class LocationService {

    private final UserLocationRepository userLocationRepository;
    private final UserRepository userRepository;

    public LocationService(UserLocationRepository userLocationRepository, UserRepository userRepository) {
        this.userLocationRepository = userLocationRepository;
        this.userRepository = userRepository;
    }

    /** Stores the user's latest position and returns the update to push to their friends. */
    @Transactional
    public LocationUpdateResponse saveLocation(AuthenticatedUser user, double latitude, double longitude) {
        Instant now = Instant.now();
        UserLocation location = userLocationRepository.findById(user.id())
                .orElseGet(() -> new UserLocation(userRepository.getReferenceById(user.id())));
        location.moveTo(latitude, longitude, now);
        userLocationRepository.save(location);
        return new LocationUpdateResponse(user.id().toString(), user.name(),
                new Coordinate(latitude, longitude), now);
    }
}
