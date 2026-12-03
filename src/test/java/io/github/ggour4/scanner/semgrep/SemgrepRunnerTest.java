package io.github.ggour4.scanner.semgrep;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class SemgrepRunnerTest {

    // Same settings as application.properties; Maven runs tests from the project root
    private SemgrepRunner createRunner(long timeoutSeconds) {
        return new SemgrepRunner("semgrep", "semgrep", timeoutSeconds, JsonMapper.builder().build());
    }

    @Test
    void findsSqlInjectionInFString() {
        String code = """
                import sqlite3

                def get_user(conn, name):
                    return conn.execute(f"SELECT * FROM users WHERE name = '{name}'")
                """;

        List<SemgrepFinding> findings = createRunner(30).scan(code);

        assertEquals(1, findings.size());
        assertEquals("sql-injection", findings.get(0).ruleId());
        assertEquals("ERROR", findings.get(0).severity());
        assertEquals(4, findings.get(0).startLine());
    }

    @Test
    void findsCommandInjection() {
        String code = """
                import os

                def ping(host):
                    os.system(f"ping -c 1 {host}")
                """;

        List<SemgrepFinding> findings = createRunner(30).scan(code);

        assertEquals(1, findings.size());
        assertEquals("command-injection", findings.get(0).ruleId());
        assertEquals(4, findings.get(0).startLine());
    }

    @Test
    void noFindingsForParameterizedQuery() {
        String code = """
                import sqlite3

                def get_user(conn, name):
                    return conn.execute("SELECT * FROM users WHERE name = ?", (name,))
                """;

        List<SemgrepFinding> findings = createRunner(30).scan(code);

        assertEquals(0, findings.size());
    }

    @Test
    void throwsWhenSemgrepTimesOut() {
        assertThrows(SemgrepException.class, () -> createRunner(0).scan("print(1)"));
    }
}