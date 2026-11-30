package io.github.ggour4.scanner.user;

public class UsernameTakenException extends RuntimeException {

    public UsernameTakenException(String username) {
        super("username '" + username + "' is already taken");
    }
}