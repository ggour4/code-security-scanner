package io.github.ggour4.scanner.user;

public record UserResponse(Long id, String username) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getUsername());
    }
}