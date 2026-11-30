package io.github.ggour4.scanner.stats;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.ggour4.scanner.scan.FindingRepository;
import io.github.ggour4.scanner.scan.LabelCount;
import io.github.ggour4.scanner.scan.ScanRepository;
import io.github.ggour4.scanner.scan.ScanStatus;

@Service
public class StatsService {

    private final ScanRepository scanRepository;
    private final FindingRepository findingRepository;

    public StatsService(ScanRepository scanRepository, FindingRepository findingRepository) {
        this.scanRepository = scanRepository;
        this.findingRepository = findingRepository;
    }

    @Transactional(readOnly = true)
    public StatsResponse getStats() {
        // Start every status at 0, so the response always contains all of them
        Map<String, Long> scansByStatus = new LinkedHashMap<>();
        for (ScanStatus status : ScanStatus.values()) {
            scansByStatus.put(status.name(), 0L);
        }
        for (LabelCount row : scanRepository.countByStatus()) {
            scansByStatus.put(row.getLabel(), row.getCount());
        }

        return new StatsResponse(
                scanRepository.count(),
                scansByStatus,
                scanRepository.countScansWithFindings(),
                findingRepository.count(),
                toMap(findingRepository.countBySeverity()),
                toMap(findingRepository.findTopRules())
        );
    }

    private Map<String, Long> toMap(List<LabelCount> rows) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (LabelCount row : rows) {
            map.put(row.getLabel(), row.getCount());
        }
        return map;
    }
}