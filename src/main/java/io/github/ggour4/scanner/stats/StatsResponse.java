package io.github.ggour4.scanner.stats;

import java.util.Map;

public record StatsResponse(
        long totalScans,
        Map<String, Long> scansByStatus,
        long scansWithFindings,
        long totalFindings,
        Map<String, Long> findingsBySeverity,
        Map<String, Long> topRules
) {
}