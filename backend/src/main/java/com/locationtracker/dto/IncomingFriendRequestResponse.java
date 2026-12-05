package com.locationtracker.dto;

import java.time.Instant;
import java.util.UUID;

public record IncomingFriendRequestResponse(UUID senderId, String senderUserName, Instant requestedAt) {
}
