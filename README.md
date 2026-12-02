# GitLab Issues API test automation

Automated backend tests for the create, read, update and delete operations of the GitLab Issues API.

## Prerequisites

- JDK 17 (Eclipse Temurin). The build is pinned to Java 17; newer JDKs are not supported by the formatter version in use.
- Docker (optional locally, used in CI): the tests run in a Maven + Temurin 17 image, so local and CI runs use the same environment.
- No local Maven installation is needed: the Maven Wrapper (`./mvnw`) downloads the pinned Maven version.
- Access to a GitLab project used only for these tests, and a GitLab access token for it.

## Configuration

The tests read their configuration from environment variables only. Secrets are never stored in the repository.

| Variable            | Description                                               | Example              |
|---------------------|-----------------------------------------------------------|----------------------|
| `GITLAB_BASE_URL`   | Host of the GitLab instance, without `/api/v4`            | `https://gitlab.com` |
| `GITLAB_PROJECT_ID` | Numeric ID of the test project                            | `12345678`           |
| `GITLAB_TOKEN`      | GitLab access token (sent as `Authorization: Bearer`)     | –                    |

```bash
export GITLAB_BASE_URL=https://gitlab.com
export GITLAB_PROJECT_ID=<your project id>
export GITLAB_TOKEN=<your token>
```

In CI the same variables come from GitHub Secrets.

## Pre-run connectivity check

Before the first test class, a single request to `GET /projects/:id/issues` checks the host, the token and the test project at once. If it fails, every test class fails with the same message that names the variable to fix, instead of many unrelated HTTP errors. The check fails the run rather than skipping it, so a broken environment is visible in CI.

| Result             | Likely cause                                                                                         |
|--------------------|------------------------------------------------------------------------------------------------------|
| Host not reachable | Wrong `GITLAB_BASE_URL` or no network                                                                |
| 401                | `GITLAB_TOKEN` is invalid, expired or revoked (OAuth2 access tokens expire after about 2 hours)      |
| 403                | The token lacks the required scope, or the Issues feature is disabled in the project                 |
| 404                | Wrong `GITLAB_PROJECT_ID`, no access to the project, or `GITLAB_BASE_URL` is not a GitLab instance   |

Limitation: the check only reads. A read-only token passes it, and write operations then fail with 403.

## How to run

```bash
# Compile, run all tests and check formatting (fails on unformatted code)
./mvnw verify

# Format all Java sources with Google Java Format
./mvnw spotless:apply

# Run only the API tests or only the end-to-end scenario
./mvnw test -Dtest='**/api/**'
./mvnw test -Dtest='**/e2e/**'

# Run only the smoke subset (used by the scheduled monitoring run)
./mvnw test -Dgroups=smoke

# Open the Allure report after a test run
./mvnw allure:serve
```

## Tech stack

- Java 17, Maven (Maven Wrapper)
- JUnit 5 in specification style (`@Nested`, `@DisplayName`)
- Rest Assured for HTTP-level assertions: status codes, headers and JSON Schema
- Jackson for mapping requests and responses to Java records
- AssertJ for assertions on deserialized models
- Allure report with every request and response; the `Authorization` header is masked
