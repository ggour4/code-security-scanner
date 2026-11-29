package io.github.ggour4.scanner.semgrep;

public record SemgrepFinding(
        String ruleId,
        String severity,
        String message,
        int startLine,
        int endLine
) {
}