package com.onlykicks.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    private static final String EMAIL_REGEX = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    public record RegisterRequest(
            @NotBlank(message = "Enter your first name.") @Size(max = 100, message = "First name is too long.")
            String firstName,
            @NotBlank(message = "Enter your last name.") @Size(max = 100, message = "Last name is too long.")
            String lastName,
            @NotBlank(message = "Enter a valid email address.") @Size(max = 255, message = "Email is too long.")
            @Email(regexp = EMAIL_REGEX, message = "Enter a valid email address.")
            String email,
            // BCrypt koristi najvise 72 bajta lozinke
            @NotNull(message = "Password needs at least 8 characters.")
            @Size(min = 8, max = 72, message = "Password needs between 8 and 72 characters.")
            String password,
            @NotBlank(message = "Add a profile photo.")
            String profileImageKey,
            @NotNull(message = "Card details are required.") @Valid
            CardRequest card) {
    }

    public record CardRequest(
            @NotNull(message = "Card number must have 16 digits.")
            @Pattern(regexp = "\\d{16}", message = "Card number must have 16 digits.")
            String number,
            @NotBlank(message = "Enter the name on the card.") @Size(max = 100, message = "Card holder name is too long.")
            String holder,
            @NotNull(message = "Card expiry must be in MM/YY format.")
            @Pattern(regexp = "(0[1-9]|1[0-2])/\\d{2}", message = "Card expiry must be in MM/YY format.")
            String expiry) {
    }

    public record LoginRequest(@NotBlank(message = "Enter your email.") String email,
                               @NotBlank(message = "Enter your password.") String password) {
    }

    public record EmailRequest(@NotBlank(message = "Enter your email.") String email) {
    }

    public record LoginResponse(String token, UserInfo user) {
    }

    public record UserInfo(long id, String firstName, String lastName, String email, String role, String avatarUrl) {
    }

    public record MessageResponse(String message) {
    }
}
