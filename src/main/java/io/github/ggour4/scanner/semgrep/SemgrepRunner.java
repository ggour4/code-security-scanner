package io.github.ggour4.scanner.semgrep;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class SemgrepRunner {
    private static final Logger log = LoggerFactory.getLogger(SemgrepRunner.class);
    private final JsonMapper jsonMapper;
    private final String executable;
    private final Path rulesDir;
    private final long timeoutSeconds;

        public SemgrepRunner(@Value("${scanner.semgrep.executable}") String executable,
                         @Value("${scanner.semgrep.rules-dir}") String rulesDir,
                         @Value("${scanner.semgrep.timeout-seconds}") long timeoutSeconds,
                         JsonMapper jsonMapper) {
        this.executable = executable;
        this.rulesDir = Path.of(rulesDir).toAbsolutePath();
        this.timeoutSeconds = timeoutSeconds;
        this.jsonMapper = jsonMapper;
    }

    
            public List<SemgrepFinding> scan(String code) {
        Path sourceFile = null;
        Path outputFile = null;
        try {
            sourceFile = Files.createTempFile("scan-", ".py");
            outputFile = Files.createTempFile("semgrep-", ".json");
            Files.writeString(sourceFile, code);

            List<String> command = new ArrayList<>();
            command.add(executable);
            command.add("scan");
            command.add("--config");
            command.add("rules.yml");
            command.add("--json");
            command.add("--metrics=off");
            command.add("--disable-version-check");
            command.add("--quiet");
            command.add(sourceFile.toString());

            ProcessBuilder builder = new ProcessBuilder(command);
            builder.directory(rulesDir.toFile());
            builder.redirectOutput(outputFile.toFile());
            builder.redirectError(ProcessBuilder.Redirect.DISCARD);

            Process process = builder.start();
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
                throw new SemgrepException("Semgrep timed out after " + timeoutSeconds + " seconds");
            }

            int exitCode = process.exitValue();
            if (exitCode != 0) {
                throw new SemgrepException("Semgrep failed with exit code " + exitCode);
            }

            String json = Files.readString(outputFile);

            return parseFindings(json);

        } catch (IOException e) {
            throw new SemgrepException("could not run Semgrep", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SemgrepException("interrupted while waiting for Semgrep", e);
        } finally {
            deleteQuietly(sourceFile);
            deleteQuietly(outputFile);
        }
    }

        private List<SemgrepFinding> parseFindings(String json) {
        JsonNode root;
        try {
            root = jsonMapper.readTree(json);
        } catch (JacksonException e) {
            throw new SemgrepException("could not parse Semgrep output", e);
        }

        JsonNode errors = root.path("errors");
        if (!errors.isEmpty()) {
            throw new SemgrepException("Semgrep reported " + errors.size() + " error(s) while analyzing the code");
        }

        List<SemgrepFinding> findings = new ArrayList<>();
        for (JsonNode result : root.path("results")) {
            String ruleId = result.path("check_id").asString();
            String severity = result.path("extra").path("severity").asString();
            String message = result.path("extra").path("message").asString();
            int startLine = result.path("start").path("line").asInt();
            int endLine = result.path("end").path("line").asInt();

            findings.add(new SemgrepFinding(ruleId, severity, message, startLine, endLine));
        }
        return findings;
    }

    private void deleteQuietly(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete temp file {}", file, e);
        }
    }
}