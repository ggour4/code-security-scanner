package io.github.ggour4.scanner.scan;

import java.util.Optional;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScanService {

    private final ScanRepository scanRepository;
    private final FindingRepository findingRepository;

    public ScanService(ScanRepository scanRepository, FindingRepository findingRepository) {
        this.scanRepository = scanRepository;
        this.findingRepository = findingRepository;
    }

    @Transactional
    public ScanResponse createScan(CreateScanRequest request) {
        Scan scan = new Scan(request.language(), request.code(), ScanStatus.COMPLETED);
        scan = scanRepository.save(scan);

        // Semgrep will be called here in step 3. For now, no findings.
        List<Finding> findings = new ArrayList<>();

        return ScanResponse.from(scan, findings);
    }

    @Transactional (readOnly = true)
    public ScanResponse getScan(Long id) {
        Optional<Scan> result = scanRepository.findById(id);
        if(result.isEmpty()) {
            throw new ScanNotFoundException(id);
        }
        Scan scan = result.get();
        List<Finding> findings = findingRepository.findByScanId(id);
        return ScanResponse.from(scan, findings);
    }
}