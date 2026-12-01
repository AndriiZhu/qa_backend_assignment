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
| `GITLAB_BASE_URL`   | Base URL of the GitLab instance                           | `https://gitlab.com` |
| `GITLAB_PROJECT_ID` | Numeric ID of the test project                            | `12345678`           |
| `GITLAB_TOKEN`      | GitLab access token (sent as `Authorization: Bearer`)     | –                    |

```bash
export GITLAB_BASE_URL=https://gitlab.com
export GITLAB_PROJECT_ID=<your project id>
export GITLAB_TOKEN=<your token>
```

In CI the same variables come from GitHub Secrets.

## How to run

```bash
# Compile, run all tests and check formatting (fails on unformatted code)
./mvnw verify

# Format all Java sources with Google Java Format
./mvnw spotless:apply
```
