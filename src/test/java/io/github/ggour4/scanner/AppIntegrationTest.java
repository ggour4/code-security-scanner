package io.github.ggour4.scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import io.github.ggour4.scanner.scan.CreateScanRequest;
import io.github.ggour4.scanner.user.LoginRequest;
import io.github.ggour4.scanner.user.RegisterRequest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApiIntegrationTest {

    private static final String PASSWORD = "correct-horse-battery";

    private static final String VULNERABLE_CODE = """
            import sqlite3

            def get_user(conn, name):
                return conn.execute(f"SELECT * FROM users WHERE name = '{name}'")
            """;

    @Autowired
    private MockMvcTester mvc;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    // ---------- Helpers ----------

    // Every test creates its own new users, so tests never depend on each other
    private String newUsername() {
        return "user_" + System.nanoTime();
    }

    private MvcTestResult postJson(String uri, Object body, String token) {
        var request = mvc.post().uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(body));
        if (token != null) {
            request = request.header("Authorization", "Bearer " + token);
        }
        return request.exchange();
    }

    private MvcTestResult get(String uri, String token) {
        return mvc.get().uri(uri).header("Authorization", "Bearer " + token).exchange();
    }

    private JsonNode json(MvcTestResult result) throws Exception {
        return jsonMapper.readTree(result.getResponse().getContentAsString());
    }

    private String registerAndLogin() throws Exception {
        String username = newUsername();
        postJson("/api/auth/register", new RegisterRequest(username, PASSWORD), null);
        MvcTestResult login = postJson("/api/auth/login", new LoginRequest(username, PASSWORD), null);
        return json(login).path("accessToken").asString();
    }

    private long createScan(String token) throws Exception {
        MvcTestResult result = postJson("/api/scans", new CreateScanRequest("python", VULNERABLE_CODE), token);
        return json(result).path("id").asLong();
    }

    // ---------- Authentication ----------

    @Test
    void registerAndLoginReturnsToken() throws Exception {
        String username = newUsername();

        MvcTestResult register = postJson("/api/auth/register", new RegisterRequest(username, PASSWORD), null);
        assertEquals(201, register.getResponse().getStatus());
        assertEquals(username, json(register).path("username").asString());

        MvcTestResult login = postJson("/api/auth/login", new LoginRequest(username, PASSWORD), null);
        assertEquals(200, login.getResponse().getStatus());
        assertTrue(json(login).path("accessToken").asString().startsWith("eyJ"));
    }

    @Test
    void registeringSameUsernameTwiceReturns409() {
        String username = newUsername();
        postJson("/api/auth/register", new RegisterRequest(username, PASSWORD), null);

        MvcTestResult second = postJson("/api/auth/register", new RegisterRequest(username, PASSWORD), null);

        assertEquals(409, second.getResponse().getStatus());
    }

    @Test
    void loginWithWrongPasswordReturns401() {
        String username = newUsername();
        postJson("/api/auth/register", new RegisterRequest(username, PASSWORD), null);

        MvcTestResult login = postJson("/api/auth/login", new LoginRequest(username, "wrong-password"), null);

        assertEquals(401, login.getResponse().getStatus());
    }

    @Test
    void scansRequireToken() {
        MvcTestResult result = mvc.get().uri("/api/scans").exchange();

        assertEquals(401, result.getResponse().getStatus());
    }

    // ---------- Scans ----------

    @Test
    void createScanFindsSqlInjection() throws Exception {
        String token = registerAndLogin();

        MvcTestResult result = postJson("/api/scans", new CreateScanRequest("python", VULNERABLE_CODE), token);

        assertEquals(201, result.getResponse().getStatus());
        JsonNode body = json(result);
        assertEquals("COMPLETED", body.path("status").asString());
        assertEquals(1, body.path("findings").size());
        assertEquals("sql-injection", body.path("findings").get(0).path("ruleId").asString());
    }

    // ---------- Authorization (IDOR) ----------

    @Test
    void userCannotSeeAnotherUsersScan() throws Exception {
        String ownerToken = registerAndLogin();
        String otherToken = registerAndLogin();
        long scanId = createScan(ownerToken);

        assertEquals(200, get("/api/scans/" + scanId, ownerToken).getResponse().getStatus());
        assertEquals(404, get("/api/scans/" + scanId, otherToken).getResponse().getStatus());
    }

    @Test
    void listShowsOnlyOwnScans() throws Exception {
        String ownerToken = registerAndLogin();
        String otherToken = registerAndLogin();
        createScan(ownerToken);

        assertEquals(1, json(get("/api/scans", ownerToken)).path("totalElements").asLong());
        assertEquals(0, json(get("/api/scans", otherToken)).path("totalElements").asLong());
    }
}