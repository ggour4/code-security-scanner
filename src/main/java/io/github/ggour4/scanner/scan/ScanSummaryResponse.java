package io.github.ggour4.scanner.scan;

import java.time.Instant;

public record ScanSummaryResponse(
        Long id,
        String language,
        ScanStatus status,
        Instant createdAt
) {

    public static ScanSummaryResponse from(Scan scan) {
        return new ScanSummaryResponse(
                scan.getId(),
                scan.getLanguage(),
                scan.getStatus(),
                scan.getCreatedAt()
        );
    }
}