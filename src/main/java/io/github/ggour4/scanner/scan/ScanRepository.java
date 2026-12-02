package io.github.ggour4.scanner.scan;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScanRepository extends JpaRepository<Scan, Long> {

    Optional<Scan> findByIdAndUserId(Long id, Long userId);

    Page<Scan> findByUserId(Long userId, Pageable pageable);

    long countByUserId(Long userId);

    @Query(value = """
            SELECT status AS label, COUNT(*) AS count
            FROM scans
            WHERE user_id = :userId
            GROUP BY status
            """, nativeQuery = true)
    List<LabelCount> countByStatus(@Param("userId") Long userId);

    @Query(value = """
            SELECT COUNT(DISTINCT s.id)
            FROM scans s
            JOIN findings f ON f.scan_id = s.id
            WHERE s.user_id = :userId
            """, nativeQuery = true)
    long countScansWithFindings(@Param("userId") Long userId);
}