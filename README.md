# Code Security Scanner API

[![CI](https://github.com/ggour4/code-security-scanner/actions/workflows/ci.yml/badge.svg)](https://github.com/ggour4/code-security-scanner/actions/workflows/ci.yml)

A REST API that statically analyzes Python code for **SQL injection** and **OS command injection**.
Code is analyzed with [Semgrep](https://semgrep.dev) using custom, tested rules — it is **never executed**.
Findings are stored in PostgreSQL, and every user gets their own scan history and statistics.

I built this alongside my undergraduate thesis on the security of LLM-generated code:
these two vulnerability classes are among the most common mistakes in code written by language models.

## Features

- Submit Python code and get findings with rule, severity and line numbers
- Custom Semgrep rules for SQL injection (CWE-89) and command injection (CWE-78), with their own test suite
- Registration and login with BCrypt-hashed passwords and JWT access tokens
- Each user can only see their own scans and statistics
- Paginated scan history and per-user statistics built with SQL aggregation
- Interactive API documentation with Swagger UI
- Integration tests against a real PostgreSQL (Testcontainers) and CI on GitHub Actions

## Quick start

The only requirement is Docker.

```bash
git clone https://github.com/ggour4/code-security-scanner.git
cd code-security-scanner
docker compose up -d --build
```

Then open **http://localhost:8080/swagger-ui.html**:

1. `POST /api/auth/register` with a username and password
2. `POST /api/auth/login` and copy the `accessToken`
3. Click **Authorize** and paste the token
4. `POST /api/scans` with some Python code

Example request body for a scan:

```json
{
  "language": "python",
  "code": "def get_user(conn, name):\n    return conn.execute(f\"SELECT * FROM users WHERE name = '{name}'\")\n"
}
```

## API

| Method | Path | Auth | Description |
|---|---|---|---|
| `POST` | `/api/auth/register` | – | Create an account |
| `POST` | `/api/auth/login` | – | Get a JWT access token (valid for 1 hour) |
| `POST` | `/api/scans` | Bearer | Scan Python code (max 50,000 characters) |
| `GET` | `/api/scans?page=0&size=20` | Bearer | Your scan history, newest first |
| `GET` | `/api/scans/{id}` | Bearer | One scan with its findings |
| `GET` | `/api/stats` | Bearer | Your statistics: scans by status, findings by severity, top rules |
| `GET` | `/api/health` | – | Health check |

Errors are returned as [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) Problem Details.

## Detection rules

The rules live in [`semgrep/rules.yml`](semgrep/rules.yml). Both rules flag a query or shell command
that is **built from a dynamic string** — string concatenation, f-strings, `%` formatting or `.format()` —
whether it is passed directly or through a variable first.

| Rule | Detects | Considered safe |
|---|---|---|
| `sql-injection` | `cursor.execute(f"... {x}")`, `"..." + x`, `"..." % x`, `"...".format(x)` | Parameterized queries: `execute("... = ?", (x,))` |
| `command-injection` | `os.system(...)`, `os.popen(...)`, `subprocess.*(..., shell=True)` with a dynamic string | `subprocess.run([...])` with an argument list; constant commands |

Every rule is test-driven: [`semgrep/rules.py`](semgrep/rules.py) contains vulnerable examples that **must** be
detected and safe examples that **must not** be.

## Architecture

```
Client
  │  HTTP + JWT
  ▼
Spring Security ── validates the token on every request
  │
  ▼
Controllers ──► Services ──► Repositories ──► PostgreSQL (Flyway migrations)
                   │
                   ▼
              SemgrepRunner ──► semgrep process (temp file, no shell, timeout)
```

## Design decisions

**Custom rules instead of the public registry.** The registry's `p/python` ruleset missed a plain SQL
injection in a helper function: its taint rules expect a known source such as `request.args`.
Custom rules are offline, deterministic, versioned with the code and covered by tests.

**Running an external tool safely.**
- Semgrep is started with `ProcessBuilder` and an argument list — no shell, so no command injection.
- Submitted code goes to a temp file with a random name, readable only by the app, and is deleted in a `finally` block.
- A timeout kills Semgrep *and* its child processes.
- Input is limited to 50,000 characters, and Semgrep runs with `--metrics=off`.

**Honest results.** If Semgrep times out or reports errors, the scan is stored as `FAILED` instead of
`COMPLETED` with zero findings — "could not check" is not the same as "nothing found".

**Short transactions.** Semgrep can take seconds, so it runs *before* the database transaction.
Holding a pooled connection during the scan would exhaust the connection pool under load.

**Security of the API itself.**
- Stateless JWT (HS256) with the algorithm pinned on validation; tokens expire after one hour.
- BCrypt password hashes. Login returns the same error, in the same time, whether or not the user exists.
- Every query is scoped to the authenticated user. Another user's scan returns `404`, not `403`,
  so its existence is not revealed (protection against IDOR / BOLA).
- Request and response DTOs instead of entities: no mass assignment, no password hashes in responses.
- Error responses never include stack traces or database details.
- The container runs as a non-root user; PostgreSQL and the API only listen on `127.0.0.1` in Docker Compose.

## Running the tests

The tests need Docker (for Testcontainers) and Semgrep (`pipx install semgrep`).

```bash
semgrep --test --config semgrep/rules.yml semgrep/rules.py   # rule tests
./mvnw test                                                  # unit and integration tests
```

## Configuration

| Variable | Default | Notes |
|---|---|---|
| `JWT_SECRET` | development key in `application.properties` | **Must** be set to your own random value outside local development: `openssl rand -base64 32` |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/scanner` | Set automatically in Docker Compose |

## Limitations and future work

- Python only, and two vulnerability classes.
- The rules are pattern-based, not data-flow based: they do not follow user input across functions or files.
- Scans are synchronous and start a new Semgrep process each time (about 1–2 seconds); a job queue would scale better.
- No rate limiting on login or scans.

## Tech stack

Java 25 · Spring Boot 4.2 · Spring Security · Spring Data JPA · PostgreSQL 18 · Flyway ·
Semgrep · JUnit 5 · Testcontainers · Docker · GitHub Actions · springdoc-openapi