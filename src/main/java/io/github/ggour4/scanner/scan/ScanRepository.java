package io.github.ggour4.scanner.scan;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ScanRepository extends JpaRepository<Scan, Long> {
        @Query(value = """
            SELECT status AS label, COUNT(*) AS count
            FROM scans
            GROUP BY status
            """, nativeQuery = true)
    List<LabelCount> countByStatus();

    @Query(value = """
            SELECT COUNT(DISTINCT s.id)
            FROM scans s
            JOIN findings f ON f.scan_id = s.id
            """, nativeQuery = true)
    long countScansWithFindings();
}