package com.locationtracker.dto;

import java.util.UUID;

public record AuthResponse(String token, String name, UUID userId) {
}
