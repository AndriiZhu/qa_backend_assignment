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

## API tests

One test class per endpoint in `src/test/java/.../api`, grouped with `@Nested` classes and one `@Feature` per class in the Allure report.

### Test design principle: one scenario, one request, one test

- A positive scenario sends one request and is one test. The test checks everything in that response (status, schema, stored data, fields that must not change) with AssertJ soft assertions (`assertSoftly`), so every failed check is reported, not only the first one.
- This keeps the request count low (see [Rate limit](#rate-limit)) without hiding failures: splitting the checks into one test per assertion would repeat the same request or share the response between tests.
- Each negative case stays a separate test with its own request, because each one checks a different rule. Error responses are checked the same way, softly: status code, an error schema and a keyword (for example the field name).
- Exception: the delete test also reads the issue back, because 204 alone does not prove the deletion.

| Endpoint                                  | Covered                                                                                                       |
|-------------------------------------------|---------------------------------------------------------------------------------------------------------------|
| `POST /projects/:id/issues`               | one test: 201, issue schema, title and description stored as sent (unicode, HTML, quotes), opened state without `closed_at`, requested project; 400 for missing or empty title and unknown `issue_type`; `not-a-date` as `due_date` is accepted and dropped (see [FINDING-1](#FINDING-1)); title length 255 / 256 |
| `GET /projects/:id/issues/:issue_iid`     | one test: 200, issue schema, same data as created; 404 for unknown issue and unknown project                  |
| `PUT /projects/:id/issues/:issue_iid`     | one request updates `title`, `description`, `due_date` and `discussion_locked`, and fields not sent (`state`, `confidential`, `labels`) keep their values; 400 for empty update and unknown `state_event`; 404 for unknown issue |
| `DELETE /projects/:id/issues/:issue_iid`  | 204 and the issue can no longer be read; 404 for unknown issue                                                |
| Authentication                            | 401 without a token and with an invalid token, checked on create: the test project is public, so anonymous reads succeed |

### Test inventory

Issues and requests per run, counted from the code (requests include creating and deleting the test data).

| Test class           | Tests | Issues created | Requests |
|----------------------|-------|----------------|----------|
| `ConnectivityTest`   | 1     | 0              | 2 (pre-run check and smoke test) |
| `CreateIssueTest`    | 7     | 3              | 10       |
| `GetIssueTest`       | 3     | 1              | 5        |
| `UpdateIssueTest`    | 4     | 2              | 8        |
| `DeleteIssueTest`    | 2     | 1              | 5        |
| `AuthenticationTest` | 2     | 0              | 2        |
| **API tests total**  | **19**| **7**          | **32**   |

### Update parameter coverage

| Parameter           | Status      | Reason                                                                                     |
|---------------------|-------------|--------------------------------------------------------------------------------------------|
| `title`             | Covered     | Several-fields update; fields not sent keep their values                                   |
| `description`       | Covered     | Several-fields update                                                                      |
| `due_date`          | Covered     | Several-fields update                                                                      |
| `discussion_locked` | Covered     | Several-fields update                                                                      |
| `state_event`       | Partially covered | Only an unknown value (400) is checked at API level; close and reopen are covered by the E2E scenario. |
| `labels`            | Not covered | Creates project labels as a side effect that issue cleanup does not remove; belongs to a disposable GitLab instance |
| `add_labels`        | Not covered | Same as `labels`                                                                           |
| `remove_labels`     | Not covered | Same as `labels`                                                                           |
| `confidential`      | Not covered | Checked only as unchanged after an update; visibility rules need a second user without access, so they belong to a disposable GitLab instance |
| `issue_type`        | Not covered | Only `issue` is used; other types (incident, test_case) bring type-specific behaviour out of scope |
| `assignee_ids`      | Not covered | Needs project members other than the token owner                                           |
| `milestone_id`      | Not covered | Needs milestones as extra test data that would have to be created and cleaned up           |
| `milestone`         | Not covered | Same as `milestone_id`                                                                     |
| `severity`          | Not covered | Applies to incidents only                                                                  |
| `updated_at`        | Not covered | Requires owner or admin rights and rewrites history; not part of the CRUD scenario          |

The exact error message text is GitLab's wording, not part of the contract, so it is not compared.

### Test data and isolation

The suite runs against gitlab.com, where many issues created in a short time can trigger spam protection. The number of issues per run is therefore kept low.

- Negative tests (400, 401, 404) do not create issues; the update tests that need an existing issue share one, created before the first of them and deleted after the test class.
- Every positive test creates its own fresh issue, so no test depends on the state another test left behind.
- Every created issue is deleted after the test or the class, also when the test fails. Negative create tests register their response too: if GitLab wrongly accepts an invalid request, the test fails and the issue is still removed.
- Titles start with a run prefix (`autotest-<date>-<time>-<n>`), so data left behind by an aborted run can be traced.

### Boundaries and observed behaviour

- Only a few representative boundary checks run through the API. Length and format rules are cheaper and more complete at unit level in the product code. See [Beyond this suite](#beyond-this-suite).
- The 255-character title limit is GitLab model behaviour, not part of the documented Issues API scope used for these tests.

## End-to-end scenario

One test in `src/test/java/.../e2e` follows the main user journey of an issue: create, read, update, close, reopen, delete, and a read that returns 404 after the delete. Close and reopen (`state_event`) are covered only here.

- The scenario is one test, not a chain of ordered tests: each stage works on the state the previous stage left behind, and ordered tests that share state cannot run on their own. Each stage is a named step in the Allure report, so a failure shows the stage where it happened.
- Each stage checks its own fields with soft assertions and stops the scenario before the next stage starts.
- The update changes only the title and the description. Field-level checks are covered by the API tests; the end-to-end test verifies the flow.
- Timestamps are compared with each other, never with the local clock: `updated_at` after the update is not before the value at creation, and `closed_at` is set and not before `created_at` after close, and empty again after reopen.
- The issue is registered for cleanup right after the create request, before any check, so it is deleted also when a later stage fails. No polling is needed: GitLab returns its own writes on the next read.

The code is layered: `IssuesClient` only sends requests and returns raw responses; `IssueSteps` (test code) turns them into business actions such as "close issue", each reported as an Allure `@Step` that fails at once if the request does not succeed; the end-to-end test is written in these steps. The API tests use the client directly, because they must check any status code, including errors.

| Test class           | Tests | Issues created | Requests |
|----------------------|-------|----------------|----------|
| `IssueLifecycleTest` | 1     | 1              | 8 (7 in the scenario, 1 cleanup delete) |
| **Suite total**      | **20**| **8**          | **40**   |

## Rate limit

GitLab.com limits API requests per user: on the Free plan, a burst limit of 100 requests per minute was observed in the `ratelimit-*` response headers. Tests run sequentially on purpose: the runtime is network-bound, so parallel runs would mostly reach the rate limit sooner. The whole suite (API tests and the end-to-end scenario) is kept under 50 requests per run, so wait about a minute between consecutive runs.

If GitLab still answers 429 Too Many Requests, the client waits for the `Retry-After` time (at most 60 seconds) and retries the request once. Retrying is safe for every method, because a 429 request was rejected before it was processed. The wait is logged with the method and the URL only; a second 429 fails the test.

## Findings

Behaviour observed on gitlab.com that differs from the documentation or from the rest of the API. None of them is a confirmed defect; they are open questions for the API owner.

Tests that cover a finding carry `@Issue("FINDING-n")`; the Allure report links them to the matching section below.

<a id="FINDING-1"></a>
### FINDING-1: Invalid `due_date` is silently dropped

- Documented expectation: `due_date` is a date in `YYYY-MM-DD` format. Other invalid fields (unknown `issue_type`, unknown `state_event`) return 400.
- Actual behaviour: `not-a-date` returns 201, and the issue is stored with `due_date: null`. `2026-13-45` behaved the same during test development.
- Impact: a client that sends a wrong date gets no error and loses the value. An open question for the API owner, not a confirmed defect.
- Test: `CreateIssueTest` "should silently drop a due date that is not a date" documents the current behaviour, so a change on either side becomes visible.

<a id="FINDING-2"></a>
### FINDING-2: Lenient `due_date` format

- Documented expectation: `YYYY-MM-DD`.
- Actual behaviour: `31-12-2026` is accepted and stored as `2026-12-31`.
- Impact: ambiguous formats may be parsed differently than the client intended.
- Test: none; observed once during test development.

<a id="FINDING-3"></a>
### FINDING-3: 404 message "Not found" for an unknown issue

- Documented expectation: other resources answer `404 <Resource> Not Found`, for example `404 Project Not Found`.
- Actual behaviour: `{"message": "404 Not found"}`.
- Impact: minor, inconsistent wording. The tests check the status and a keyword, not the exact text.
- Test: `GetIssueTest` "should return 404 for an unknown issue iid".

### Defect policy

A test that fails because of a confirmed product defect is disabled with `@Disabled`, a reason and a link to the finding. This is part of an agreed defect process: the defect is reported, tracked, and the test is enabled again when the fix is released. A disabled test without a tracked defect is not allowed. No test is disabled at the moment.

## Beyond this suite

### Unit level (owned by the GitLab team)

These rules have many combinations and are cheaper and more complete in unit tests of the product code, which is not available here. The API suite therefore checks only representative cases.

- Title length validation: every length around the 255-character limit, including multi-byte characters.
- `due_date` parsing: accepted formats, invalid calendar dates, leap years (see [FINDING-1](#FINDING-1) and [FINDING-2](#FINDING-2)).
- `state_event` transitions: close a closed issue, reopen an open one, and which fields change with each transition.
- Label string parsing: separators, whitespace, duplicates and special characters in the comma-separated `labels` value.
- Permission checks per role: which roles may create, update, close and delete an issue.

### In a controlled environment (own GitLab instance)

These checks need a GitLab instance that the tests own. They are not run against gitlab.com, because it is a shared public service with a burst limit of 100 requests per minute per user and spam protection for many issues created in a short time.

- Rate limit boundary: send exactly the limit within the window; the last allowed request succeeds, and the next one returns 429 with `Retry-After` and `ratelimit-*` headers. This also exercises the client's 429 retry for real.
- Parallel runs: run the suite with JUnit parallel execution to check that the test data of parallel tests stays isolated, and send concurrent updates to the same issue.

## Allure report

The report groups the tests the same way in two views. Behaviors: epic (`API tests`, `E2E tests`), feature (one per endpoint, for example `Create issue`) and story (the `@Nested` group, for example `With invalid data`). Suites: parent suite (the test level), suite (the endpoint, for example `POST /projects/:id/issues`) and sub-suite (the same group). Allure has no annotation for suites and names a suite after the innermost class, so groups with the same name in different classes would merge; the `AllureSuiteLabels` extension therefore builds the suite labels from `@Epic`, the class `@DisplayName` and `@Story`. The Packages view follows the Java classes.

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
- AspectJ weaver (Surefire `-javaagent`), required by Allure to report `@Step` methods
