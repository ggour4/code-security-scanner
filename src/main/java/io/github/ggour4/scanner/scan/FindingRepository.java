package io.github.ggour4.scanner.scan;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FindingRepository extends JpaRepository<Finding, Long> {

    List<Finding> findByScanId(Long scanId);
        @Query(value = """
            SELECT f.severity AS label, COUNT(*) AS count
            FROM findings f
            JOIN scans s ON s.id = f.scan_id
            GROUP BY f.severity
            ORDER BY count DESC
            """, nativeQuery = true)
    List<LabelCount> countBySeverity();

    @Query(value = """
            SELECT f.rule_id AS label, COUNT(*) AS count
            FROM findings f
            JOIN scans s ON s.id = f.scan_id
            GROUP BY f.rule_id
            ORDER BY count DESC
            LIMIT 5
            """, nativeQuery = true)
    List<LabelCount> findTopRules();
}