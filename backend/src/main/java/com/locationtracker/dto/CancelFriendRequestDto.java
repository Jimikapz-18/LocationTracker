package com.locationtracker.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record CancelFriendRequestDto(@NotNull UUID receiverId) {
}
