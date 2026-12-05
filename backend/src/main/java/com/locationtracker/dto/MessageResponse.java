package com.locationtracker.dto;

/** Error and info body; the Angular client reads {@code error.message}. */
public record MessageResponse(String message) {
}
