package com.devsage.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class UserDtos {
    private UserDtos() {}

    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 50) @Pattern(regexp = "[A-Za-z0-9._-]+") String username,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @Size(max = 100) String displayName,
            @Size(max = 50) String team) {}

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}

    public record UserView(Long id, String username, String email, String displayName, Role role, String team,
                           boolean enabled, Instant createdAt) {
        public static UserView of(User u) {
            return new UserView(u.getId(), u.getUsername(), u.getEmail(), u.getDisplayName(), u.getRole(),
                    u.getTeam(), u.isEnabled(), u.getCreatedAt());
        }
    }

    public record AuthResponse(String token, UserView user) {}

    public record UpdateUserRequest(Role role, @Size(max = 50) String team, Boolean enabled) {}
}
