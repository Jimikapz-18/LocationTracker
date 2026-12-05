package com.locationtracker.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Explicit names keep the "is" prefix in JSON, which the Angular client expects. */
public record FriendStatusDto(
        @JsonProperty("isSentRequestToUser") boolean isSentRequestToUser,
        @JsonProperty("isReceivedRequestFromUser") boolean isReceivedRequestFromUser,
        @JsonProperty("isFriend") boolean isFriend) {

    public static FriendStatusDto none() {
        return new FriendStatusDto(false, false, false);
    }
}
