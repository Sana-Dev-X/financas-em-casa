package dev.sanadev.financas.auth;

import dev.sanadev.financas.user.UserResponse;
import java.time.Instant;

public record AuthResponse(String token, Instant expiresAt, UserResponse user) {
}
