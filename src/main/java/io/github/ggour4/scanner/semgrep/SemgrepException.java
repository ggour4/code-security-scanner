package io.github.ggour4.scanner.semgrep;

public class SemgrepException extends RuntimeException {

    public SemgrepException(String message) {
        super(message);
    }

    public SemgrepException(String message, Throwable cause) {
        super(message, cause);
    }
}