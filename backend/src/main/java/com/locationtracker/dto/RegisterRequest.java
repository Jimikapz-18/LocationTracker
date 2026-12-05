package com.locationtracker.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record RegisterRequest(
        @NotBlank String name,
        @NotBlank String userName,
        @NotBlank @Email String email,
        @NotBlank String password) {
}
