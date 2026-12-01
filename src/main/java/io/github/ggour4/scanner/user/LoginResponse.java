package io.github.ggour4.scanner.user;

public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
}