package com.locationtracker.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.locationtracker.model.UserLocation;

public interface UserLocationRepository extends JpaRepository<UserLocation, UUID> {
}
