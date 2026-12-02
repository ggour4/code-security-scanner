package io.github.ggour4.scanner.scan;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import io.github.ggour4.scanner.common.PageResponse;
import io.github.ggour4.scanner.semgrep.SemgrepException;
import io.github.ggour4.scanner.semgrep.SemgrepFinding;
import io.github.ggour4.scanner.semgrep.SemgrepRunner;
import io.github.ggour4.scanner.user.AppUser;
import io.github.ggour4.scanner.user.UserRepository;

@Service
public class ScanService {

    private static final Logger log = LoggerFactory.getLogger(ScanService.class);

    private final ScanRepository scanRepository;
    private final FindingRepository findingRepository;
    private final UserRepository userRepository;
    private final SemgrepRunner semgrepRunner;
    private final TransactionTemplate transactionTemplate;

    public ScanService(ScanRepository scanRepository, FindingRepository findingRepository,
                       UserRepository userRepository, SemgrepRunner semgrepRunner,
                       TransactionTemplate transactionTemplate) {
        this.scanRepository = scanRepository;
        this.findingRepository = findingRepository;
        this.userRepository = userRepository;
        this.semgrepRunner = semgrepRunner;
        this.transactionTemplate = transactionTemplate;
    }

    public ScanResponse createScan(CreateScanRequest request, Long userId) {
        // Run Semgrep first, outside of any database transaction (it can take seconds)
        List<SemgrepFinding> semgrepFindings = new ArrayList<>();
        ScanStatus status;
        try {
            semgrepFindings = semgrepRunner.scan(request.code());
            status = ScanStatus.COMPLETED;
        } catch (SemgrepException e) {
            log.warn("Scan failed: {}", e.getMessage());
            status = ScanStatus.FAILED;
        }

        return saveScan(request, userId, status, semgrepFindings);
    }

    private ScanResponse saveScan(CreateScanRequest request, Long userId, ScanStatus status,
                                  List<SemgrepFinding> semgrepFindings) {
        // Save the scan and its findings together, in one short transaction
        return transactionTemplate.execute(tx -> {
            AppUser user = userRepository.getReferenceById(userId);
            Scan scan = scanRepository.save(new Scan(user, request.language(), request.code(), status));

            List<Finding> findings = new ArrayList<>();
            for (SemgrepFinding sf : semgrepFindings) {
                findings.add(new Finding(scan, sf.ruleId(), sf.severity(), sf.message(), sf.startLine(), sf.endLine()));
            }
            findingRepository.saveAll(findings);

            return ScanResponse.from(scan, findings);
        });
    }

    @Transactional(readOnly = true)
    public ScanResponse getScan(Long id, Long userId) {
        // Only the owner can see a scan; for anyone else it does not exist (404, not 403)
        Optional<Scan> result = scanRepository.findByIdAndUserId(id, userId);
        if (result.isEmpty()) {
            throw new ScanNotFoundException(id);
        }
        Scan scan = result.get();

        List<Finding> findings = findingRepository.findByScanId(id);

        return ScanResponse.from(scan, findings);
    }

    @Transactional(readOnly = true)
    public PageResponse<ScanSummaryResponse> listScans(Long userId, int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Page<Scan> scans = scanRepository.findByUserId(userId, pageRequest);

        List<ScanSummaryResponse> content = new ArrayList<>();
        for (Scan scan : scans.getContent()) {
            content.add(ScanSummaryResponse.from(scan));
        }

        return new PageResponse<>(content, scans.getNumber(), scans.getSize(),
                scans.getTotalElements(), scans.getTotalPages());
    }
}