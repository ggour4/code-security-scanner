package io.github.ggour4.scanner.scan;

public class ScanNotFoundException extends RuntimeException {

    public ScanNotFoundException(Long id) {
        super("scan " + id + " not found");
    }
}