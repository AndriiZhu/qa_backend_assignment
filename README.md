# GitLab Issues API test automation

[![CI](https://github.com/AndriiZhu/qa_backend_assignment/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/AndriiZhu/qa_backend_assignment/actions/workflows/ci.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=AndriiZhu_qa_backend_assignment&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=AndriiZhu_qa_backend_assignment)
[![Allure report](https://img.shields.io/badge/Allure-report-orange)](https://andriizhu.github.io/qa_backend_assignment/)

**See it running**

- [Allure report](https://andriizhu.github.io/qa_backend_assignment/): the latest test report from the `master` branch on GitHub Pages, with trends of earlier runs.
- [CI runs](https://github.com/AndriiZhu/qa_backend_assignment/actions/workflows/ci.yml): every pull request and push to `master` runs the static checks, the API tests and the end-to-end scenario in GitHub Actions.
- [SonarCloud dashboard](https://sonarcloud.io/summary/new_code?id=AndriiZhu_qa_backend_assignment): code quality of the framework code and the result of its quality gate.

Automated backend tests for the create, read, update and delete operations of the GitLab Issues API, written in Java with Rest Assured and JUnit 5. API tests check each endpoint (status codes, response schema, stored data, errors and boundaries), and one end-to-end test follows the life cycle of an issue; both run against gitlab.com in GitHub Actions and publish an Allure report. Behaviour that differs from the documentation is recorded as [findings](#findings).

Quick start: see [How to run](#how-to-run).

## What is implemented

### Architecture

The code is layered: `IssuesClient` only sends requests and returns raw responses; `IssueSteps` (test code) turns them into business actions such as "close issue", each reported as an Allure `@Step` that fails at once if the request does not succeed; the end-to-end test is written in these steps. The API tests use the client directly, because they must check any status code, including errors.

#### Tech stack

- Java 17, Maven (Maven Wrapper)
- JUnit 5 in specification style (`@Nested`, `@DisplayName`)
- Rest Assured for HTTP-level assertions: status codes, headers and JSON Schema
- Jackson for mapping requests and responses to Java records
- AssertJ for assertions on deserialized models
- Allure report with every request and response; the `Authorization` header is masked
- AspectJ weaver (Surefire `-javaagent`), required by Allure to report `@Step` methods
- Spotless with Google Java Format, SonarCloud
- GitHub Actions, Docker image `maven:3.10.2-eclipse-temurin-17-noble`

### Pre-run connectivity check

Before the first test class, a single request to `GET /projects/:id/issues` checks the host, the token and the test project at once. If it fails, every test class fails with the same message that names the variable to fix, instead of many unrelated HTTP errors. The check fails the run rather than skipping it, so a broken environment is visible in CI.

| Result             | Likely cause                                                                                         |
|--------------------|------------------------------------------------------------------------------------------------------|
| Host not reachable | Wrong `GITLAB_BASE_URL` or no network                                                                |
| 401                | `GITLAB_TOKEN` is invalid, expired or revoked (OAuth2 access tokens expire after about 2 hours)      |
| 403                | The token lacks the required scope, or the Issues feature is disabled in the project                 |
| 404                | Wrong `GITLAB_PROJECT_ID`, no access to the project, or `GITLAB_BASE_URL` is not a GitLab instance   |

Limitation: the check only reads. A read-only token passes it, and write operations then fail with 403.

### API tests

One test class per endpoint in `src/test/java/.../api`, grouped with `@Nested` classes and one `@Feature` per class in the Allure report.

#### Test design principle: one scenario, one request, one test

- A positive scenario sends one request and is one test. The test checks everything in that response (status, schema, stored data, fields that must not change) with AssertJ soft assertions (`assertSoftly`), so every failed check is reported, not only the first one.
- This keeps the request count low (see [Rate limit](#rate-limit)) without hiding failures: splitting the checks into one test per assertion would repeat the same request or share the response between tests.
- Each negative case stays a separate test with its own request, because each one checks a different rule. Error responses are checked the same way, softly: status code, an error schema and a keyword (for example the field name).
- Exception: the delete test also reads the issue back, because 204 alone does not prove the deletion.

#### Coverage

| Endpoint | Covered |
|----------|---------|
| `POST /projects/:id/issues` | <ul><li>One test: 201, issue schema, title and description stored as sent (unicode, HTML, quotes), opened state without `closed_at`, requested project</li><li>400 for missing, empty or whitespace-only title and unknown `issue_type`</li><li>`not-a-date` as `due_date` is accepted and dropped (see [FINDING-1](#finding-1))</li><li>Title length 255 / 256</li></ul> |
| `GET /projects/:id/issues/:issue_iid` | <ul><li>One test: 200, issue schema, same data as created</li><li>404 for unknown issue, negative iid and unknown project</li><li>400 for a non-numeric iid</li></ul> |
| `PUT /projects/:id/issues/:issue_iid` | <ul><li>One request updates `title`, `description`, `due_date` and `discussion_locked`, and fields not sent (`state`, `confidential`, `labels`) keep their values</li><li>`description` length 1,048,576 / 1,048,577</li><li>400 for empty update, unknown `state_event` and non-boolean `confidential`</li><li>404 for unknown issue</li></ul> |
| `DELETE /projects/:id/issues/:issue_iid` | <ul><li>204 and the issue can no longer be read</li><li>404 for unknown issue and for an issue that is already deleted</li></ul> |
| `POST /projects/:id/issues/:issue_iid/subscribe` and `/unsubscribe` (additional practice, beyond the assignment) | <ul><li>The issue creator is subscribed by default; an anonymous reader sees `subscribed: false`</li><li>201 and the new `subscribed` value in the response for subscribe and unsubscribe</li><li>304 for a repeated subscribe or unsubscribe</li></ul> |
| Authentication | <ul><li>401 without a token and with an invalid token</li><li>Checked on create: the test project is public, so anonymous reads succeed</li></ul> |

The exact error message text is GitLab's wording, not part of the contract, so it is not compared.

#### Update parameter coverage

| Parameter           | Status      | Reason                                                                                     |
|---------------------|-------------|--------------------------------------------------------------------------------------------|
| `title`             | Covered     | Several-fields update; fields not sent keep their values                                   |
| `description`       | Covered     | Several-fields update; length limit 1,048,576 accepted, 1,048,577 rejected                  |
| `due_date`          | Covered     | Several-fields update                                                                      |
| `discussion_locked` | Covered     | Several-fields update                                                                      |
| `state_event`       | Partially covered | Only an unknown value (400) is checked at API level; close and reopen are covered by the E2E scenario. |
| `labels`            | Not covered | Creates project labels as a side effect that issue cleanup does not remove; belongs to a disposable GitLab instance |
| `add_labels`        | Not covered | Same as `labels`                                                                           |
| `remove_labels`     | Not covered | Same as `labels`                                                                           |
| `confidential`      | Partially covered | A non-boolean value returns 400, and the value is checked as unchanged after an update; visibility rules need a second user without access, so they belong to a disposable GitLab instance. `yes` is accepted as `true` (see [FINDING-4](#finding-4)) |
| `issue_type`        | Not covered | Only `issue` is used; other types (incident, test_case) bring type-specific behaviour out of scope |
| `assignee_ids`      | Not covered | Needs project members other than the token owner                                           |
| `milestone_id`      | Not covered | Needs milestones as extra test data that would have to be created and cleaned up           |
| `milestone`         | Not covered | Same as `milestone_id`                                                                     |
| `severity`          | Not covered | Applies to incidents only                                                                  |
| `updated_at`        | Not covered | Requires owner or admin rights and rewrites history; not part of the CRUD scenario          |

#### Test data and isolation

The suite runs against gitlab.com, where many issues created in a short time can trigger spam protection. The number of issues per run is therefore kept low.

- Negative tests (400, 401, 404) do not create issues; the update tests that need an existing issue (rejected updates and the description length limit) share one, created before the first of them and deleted after the test class. The repeated delete test is the exception: it needs an issue that existed and was deleted.
- Every positive test creates its own fresh issue, so no test depends on the state another test left behind.
- Every created issue is deleted after the test or the class, also when the test fails. Negative create tests register their response too: if GitLab wrongly accepts an invalid request, the test fails and the issue is still removed.
- Titles start with a run prefix (`autotest-<date>-<time>-<n>`), so data left behind by an aborted run can be traced.

#### Boundaries and observed behaviour

- Only a few representative boundary checks run through the API. Length and format rules are cheaper and more complete at unit level in the product code. See [Unit level](#unit-level-owned-by-the-gitlab-team).
- The 255-character title limit is GitLab model behaviour, not part of the documented Issues API scope used for these tests.
- The 1,048,576-character `description` limit is documented. It is checked on update with the shared issue, so the boundary needs no extra issue. The stored description is compared with a boolean check, so a failure does not print 1 MiB of text; the request and response attachments in the Allure report are about 1 MiB each.
- Invalid issue iids in the path: a non-numeric iid fails the type check (400), a negative iid passes it and is not found (404).

### End-to-end scenario

One test in `src/test/java/.../e2e` follows the main user journey of an issue: create, read, update, close, reopen, delete, and a read that returns 404 after the delete. Close and reopen (`state_event`) are covered only here.

- The scenario is one test, not a chain of ordered tests: each stage works on the state the previous stage left behind, and ordered tests that share state cannot run on their own. Each stage is a named step in the Allure report, so a failure shows the stage where it happened.
- Each stage checks its own fields with soft assertions and stops the scenario before the next stage starts.
- The update changes only the title and the description. Field-level checks are covered by the API tests; the end-to-end test verifies the flow.
- Timestamps are compared with each other, never with the local clock: `updated_at` after the update is not before the value at creation, and `closed_at` is set and not before `created_at` after close, and empty again after reopen.
- The issue is registered for cleanup right after the create request, before any check, so it is deleted also when a later stage fails. No polling is needed: GitLab returns its own writes on the next read.

### Rate limit

GitLab.com limits API requests per user: on the Free plan, a burst limit of 100 requests per minute was observed in the `ratelimit-*` response headers. Tests run sequentially on purpose: the runtime is network-bound, so parallel runs would mostly reach the rate limit sooner. The whole suite (API tests and the end-to-end scenario) sends about 50 requests per run, half of the burst limit, so wait about a minute between consecutive runs.

If GitLab still answers 429 Too Many Requests, the client waits for the `Retry-After` time (at most 60 seconds) and retries the request once. Retrying is safe for every method, because a 429 request was rejected before it was processed. The wait is logged with the method and the URL only; a second 429 fails the test.

### Findings

Behaviour observed on gitlab.com that differs from the documentation or from the rest of the API. None of them is a confirmed defect; they are open questions for the API owner.

Tests that cover a finding carry `@Issue("finding-n")`; the Allure report links them to the matching section below.

#### FINDING-1

**Invalid `due_date` is silently dropped**

- Documented expectation: `due_date` is a date in `YYYY-MM-DD` format. Other invalid fields (unknown `issue_type`, unknown `state_event`) return 400.
- Actual behaviour: `not-a-date` returns 201, and the issue is stored with `due_date: null`. `2026-13-45` behaved the same during test development.
- Impact: a client that sends a wrong date gets no error and loses the value. An open question for the API owner, not a confirmed defect.
- Test: `CreateIssueTest` "should silently drop a due date that is not a date" documents the current behaviour, so a change on either side becomes visible.

#### FINDING-2

**Lenient `due_date` format**

- Documented expectation: `YYYY-MM-DD`.
- Actual behaviour: `31-12-2026` is accepted and stored as `2026-12-31`.
- Impact: ambiguous formats may be parsed differently than the client intended.
- Test: none; observed once during test development.

#### FINDING-3

**404 message "Not found" for an unknown issue**

- Documented expectation: other resources answer `404 <Resource> Not Found`, for example `404 Project Not Found`.
- Actual behaviour: `{"message": "404 Not found"}`.
- Also observed: a repeated delete of an already deleted issue answers `404 Issue Not Found`, so the wording depends on whether the iid ever existed.
- Impact: minor, inconsistent wording. The tests check the status and a keyword, not the exact text.
- Test: `GetIssueTest` "should return 404 for an unknown issue iid".

#### FINDING-4

**Lenient boolean values**

- Documented expectation: `confidential` is a boolean.
- Actual behaviour: `"yes"` is accepted and stored as `confidential: true`; a value such as `not-a-boolean` returns 400 `confidential is invalid`.
- Impact: a client that sends a word instead of `true` or `false` may change the visibility of an issue without noticing. An open question for the API owner, not a confirmed defect.
- Test: none; observed once during test development. The API test checks the rejected value only.

#### Defect policy

A test that fails because of a confirmed product defect is disabled with `@Disabled`, a reason and a link to the finding. This is part of an agreed defect process: the defect is reported, tracked, and the test is enabled again when the fix is released. A disabled test without a tracked defect is not allowed. No test is disabled at the moment.

### CI pipeline

The workflow `.github/workflows/ci.yml` runs on every push and pull request to `master`, and on demand. Both jobs run in the Docker image used for the [Docker run](#docker-run) with `./mvnw`, so CI uses the same Java and Maven versions as a local run.

#### Current pipeline

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 400, "nodeSpacing": 60}}}%%
graph TD
  subgraph triggers["Triggers"]
    trigger["Pull request or push to master<br/>Manual run (workflow_dispatch)"]
  end
  subgraph staticJob["Job static-checks"]
    spotless["Compile and Spotless check"] --> sonar["SonarCloud analysis and quality gate"]
  end
  subgraph testsJob["Job tests: against the live GitLab environment (gitlab.com)"]
    api["API tests"] --> e2e["End-to-end test"]
    e2e --> report["Allure report"]
  end
  subgraph outputs["Report"]
    artifact["Artifact allure-report<br/>every run"]
    pages["GitHub Pages with history<br/>master only"]
  end
  trigger --> spotless
  sonar --> api
  report --> artifact
  report --> pages
```

| Job                 | Steps                                                                                                         |
|---------------------|---------------------------------------------------------------------------------------------------------------|
| `Static checks`     | Compile, check formatting (Spotless), SonarCloud analysis with its quality gate                               |
| `API and E2E tests` | API tests, then the end-to-end scenario, then the Allure report; each step runs also when an earlier one fails |

- One run at a time: all runs share one GitLab user and its rate limit, so the workflow uses one concurrency group. A running pipeline is never cancelled, so its tests always delete the issues they created.
- Secrets: `GITLAB_TOKEN` and `SONAR_TOKEN`. Pull requests from forks get no secrets, so the tests job and the SonarCloud analysis are skipped with a notice instead of failing.

### Allure reporting

The Allure report is attached to every CI run as the `allure-report` artifact. Runs on `master` also publish it to [GitHub Pages](https://andriizhu.github.io/qa_backend_assignment/) together with the history of earlier runs, so the report shows trends.

The report groups the tests the same way in two views. Behaviors: epic (`API tests`, `E2E tests`), feature (one per endpoint, for example `Create issue`) and story (the `@Nested` group, for example `With invalid data`). Suites: parent suite (the test level), suite (the endpoint, for example `POST /projects/:id/issues`) and sub-suite (the same group). Allure has no annotation for suites and names a suite after the innermost class, so groups with the same name in different classes would merge; the `AllureSuiteLabels` extension therefore builds the suite labels from `@Epic`, the class `@DisplayName` and `@Story`. The Packages view follows the Java classes.

### Static checks

- Spotless with Google Java Format: `./mvnw verify` checks the formatting and fails the build on unformatted code, locally and in CI; `./mvnw spotless:apply` formats all Java sources.
- SonarCloud analyses the framework code with a quality gate in CI, without a coverage condition: writing tests for the test framework is out of scope.

## Beyond this suite

### Target pipeline

The same suite in a full backend delivery flow, with the backend and the tests in one repository. Green boxes exist today; grey dashed boxes are planned.

```mermaid
%%{init: {"flowchart": {"wrappingWidth": 400, "nodeSpacing": 60}}}%%
graph TD
  subgraph pullRequest["Pull request: controlled environment"]
    backendChange["Backend code change"]
    testChange["Test code change"]
    build["Build and unit tests<br/>backend changes only"]
    staticChecks["Static checks: one SonarCloud project,<br/>sources and tests analysed separately"]
    containerTests["API and E2E tests against the backend in containers<br/>wider scope: rate limit boundary, parallel runs, destructive cases"]
    mergeGate{"Merge when green"}
    backendChange --> build
    build --> staticChecks
    testChange --> staticChecks
    staticChecks --> containerTests
    containerTests --> mergeGate
  end
  subgraph afterMerge["After merge: test environment"]
    deploy["Deploy to the test environment<br/>backend changes only"]
    verification["Post-deploy verification<br/>this API and E2E suite"]
    allure["Allure report on GitHub Pages"]
    notify["Summary to Slack / Teams"]
    promotion["Promotion gate to the next environment"]
    deploy --> verification
    verification --> allure
    allure --> notify
    notify --> promotion
  end
  subgraph production["Production"]
    monitoring["Monitoring<br/>Sentry error tracking + scheduled read-only smoke subset of tests"]
  end
  promotion --> monitoring
  mergeGate --> deploy
  mergeGate --> verification
  subgraph legend["Legend"]
    direction LR
    legendExists["Exists today"]
    legendPlanned["Planned"]
  end
  monitoring ~~~ legend

  classDef exists fill:#d1f0d8,stroke:#1a7f37,stroke-width:2px,color:#000
  classDef planned fill:#f0f0f0,stroke:#8c8c8c,stroke-dasharray:5 5,color:#555
  class testChange,staticChecks,verification,allure,legendExists exists
  class backendChange,build,containerTests,mergeGate,deploy,notify,promotion,monitoring,legendPlanned planned
```

The wider-scope tests are described in [In a controlled environment](#in-a-controlled-environment-own-gitlab-instance). The suite can also live in a separate repository, as it does now, triggered by the deployment through `repository_dispatch`.

### Unit level (owned by the GitLab team)

These rules have many combinations and are cheaper and more complete in unit tests of the product code, which is not available here. The API suite therefore checks only representative cases.

- Title and description length validation: the API suite checks the boundaries themselves (title 255 / 256, description 1,048,576 / 1,048,577); unit tests cover every length around them and multi-byte characters.
- Boolean coercion: which strings are accepted as booleans (see [FINDING-4](#finding-4)).
- iid path parsing: non-numeric, negative and zero values; the API suite checks one non-numeric and one negative iid.
- Full field-by-field contract of create and update: one recursive comparison of the expected and the actual JSON (for example AssertJ `usingRecursiveComparison` or JSONAssert) belongs to lower test levels. The API suite checks representative fields only, to keep the number of requests and issues low.
- `due_date` parsing: accepted formats, invalid calendar dates, leap years (see [FINDING-1](#finding-1) and [FINDING-2](#finding-2)).
- `state_event` transitions: close a closed issue, reopen an open one, and which fields change with each transition.
- Label string parsing: separators, whitespace, duplicates and special characters in the comma-separated `labels` value.
- Permission checks per role: which roles may create, update, close and delete an issue.

### In a controlled environment (own GitLab instance)

These checks need a GitLab instance that the tests own, for example GitLab in containers as in the [target pipeline](#target-pipeline). They are not run against gitlab.com, because it is a shared public service with a burst limit of 100 requests per minute per user and spam protection for many issues created in a short time.

- Rate limit boundary: send exactly the limit within the window; the last allowed request succeeds, and the next one returns 429 with `Retry-After` and `ratelimit-*` headers. This also exercises the client's 429 retry for real.
- Parallel runs: run the suite with JUnit parallel execution to check that the test data of parallel tests stays isolated, and send concurrent updates to the same issue.
- Load: response times and error rates of the issue endpoints under many concurrent users, for example with JMeter.
- Destructive cases: delete or archive the test project, revoke the token or change the member's role during a run, and check the error responses.

### In production

- Know before the customer calls: tests prove a release was correct, monitoring tells us when production stops being correct. Error tracking (e.g. Sentry) on the backend, plus a read-only smoke subset of this suite running on a schedule against production, alerts the team on new errors or failed checks before a customer reports them.

## How to run

### Prerequisites

- JDK 17 (Eclipse Temurin). The build is pinned to Java 17; newer JDKs are not supported by the formatter version in use.
- Docker (optional locally, used in CI): the tests run in the `maven:3.10.2-eclipse-temurin-17-noble` image, so local and CI runs use the same environment.
- No local Maven installation is needed: the Maven Wrapper (`./mvnw`) downloads the pinned Maven version.
- Access to a GitLab project used only for these tests, and a GitLab access token for it.

### Configuration

The tests read their configuration from environment variables only. Secrets are never stored in the repository.

| Variable            | Description                                               | Example              |
|---------------------|-----------------------------------------------------------|----------------------|
| `GITLAB_BASE_URL`   | Host of the GitLab instance; the client appends `/api/v4`, do not include it | `https://gitlab.com` |
| `GITLAB_PROJECT_ID` | Numeric ID of the test project                            | `12345678`           |
| `GITLAB_TOKEN`      | GitLab access token (sent as `Authorization: Bearer`)     | –                    |

```bash
export GITLAB_BASE_URL=https://gitlab.com
export GITLAB_PROJECT_ID=<your project id>
# GITLAB_TOKEN: see "Access token" below
```

`export` sets the variables in the current shell only. Do not commit tokens: for repeated local runs, keep the variables in an untracked `.env` file (already in `.gitignore`) loaded by your shell or by a tool such as direnv.

In CI the token comes from the repository secret `GITLAB_TOKEN`, and `GITLAB_BASE_URL` and `GITLAB_PROJECT_ID` from repository variables.

### Access token

The client sends any GitLab access token in the `Authorization: Bearer` header, so the code is the same for both token types:

- Local runs: option A or option B below.
- CI: a personal access token (option A). An OAuth2 access token expires after about 2 hours, and every refresh returns a new refresh token and invalidates the old one. A static CI secret therefore cannot hold a working OAuth2 token, while a personal access token stays valid until its expiry date.

Both token types need the `api` scope: the tests create, update and delete issues.

#### Option A: personal access token (simplest, also used in CI)

1. In GitLab, open **User settings > Access > Personal access tokens** and add a token with the `api` scope and a short expiry date.
2. Set it in the current shell. `read -s` does not show the token and keeps it out of the shell history:

```bash
read -rs GITLAB_TOKEN && export GITLAB_TOKEN
```

#### Option B: OAuth2 access token (device authorization grant)

OAuth2 is the assignment requirement; this flow was verified end to end against gitlab.com. The device authorization grant needs no client secret and no redirect handling, only a browser to approve the access. The commands below use `curl` and `jq`, and must run in the same shell session.

1. In GitLab, open **User settings > Access > Applications** (avatar > **Edit profile**) and add an application: scope `api`, **Confidential** cleared, **Device authorization grant** selected. The form also asks for a redirect URI, which this flow does not use (for example `http://localhost`). After saving, copy the **Application ID** field (a long hexadecimal string): it is the `client_id`. The number in the page URL is not the client ID, and GitLab answers `invalid_client` to it.
2. Request a device code and show the code to enter:

```bash
export GITLAB_CLIENT_ID=<Application ID field>
response=$(curl -s -X POST https://gitlab.com/oauth/authorize_device \
  --data-urlencode "client_id=$GITLAB_CLIENT_ID" \
  --data-urlencode "scope=api")
echo "$response" | jq '{verification_uri, user_code, expires_in}'
```

3. Open `verification_uri` in a browser, enter `user_code` and authorize the application, within `expires_in` seconds.
4. Exchange the device code for an access token. The token goes straight into `GITLAB_TOKEN` and is not printed:

```bash
export GITLAB_TOKEN=$(curl -s -X POST https://gitlab.com/oauth/token \
  --data-urlencode "client_id=$GITLAB_CLIENT_ID" \
  --data-urlencode "device_code=$(echo "$response" | jq -r .device_code)" \
  --data-urlencode "grant_type=urn:ietf:params:oauth:grant-type:device_code" \
  | jq -r .access_token)
```

If `GITLAB_TOKEN` is `null`, the access was not approved yet or the device code expired: approve it and repeat step 4, or start again from step 2.

The access token is valid for about 2 hours; after that, the pre-run connectivity check fails with 401.

### Local run

```bash
# Compile, run all tests and check formatting (fails on unformatted code)
./mvnw verify

# Format all Java sources with Google Java Format
./mvnw spotless:apply

# Run only the API tests or only the end-to-end scenario
./mvnw test -Dtest='**/api/**'
./mvnw test -Dtest='**/e2e/**'
```

### Docker run

Run the build in the same Docker image as CI, from the project directory:

```bash
docker run --rm -v "$PWD":/workspace -w /workspace -v "$HOME/.m2":/root/.m2 \
  -e GITLAB_BASE_URL -e GITLAB_PROJECT_ID -e GITLAB_TOKEN \
  maven:3.10.2-eclipse-temurin-17-noble ./mvnw -B verify
```

- The project directory is mounted as the working directory, so `target/` (with `target/allure-results`) stays on the host after the container stops.
- `~/.m2` is mounted as the Maven cache, so dependencies are downloaded only once.
- `-e NAME` without a value passes the variable from the current shell, so the token does not appear in the command or the shell history.

### Opening the report

After a local or a Docker run, the results are in `target/allure-results` on the host:

```bash
./mvnw allure:serve
```

## Assumptions and trade-offs

- The tests run against gitlab.com (Free plan) in a fixed project used only for these tests; only Free-tier fields are asserted.
- A live shared service limits the suite: one run creates 9 issues and sends about 50 requests, including test data setup and cleanup. That is half of the observed burst limit of 100 requests per minute and few enough issues to stay clear of spam protection, so the tests run sequentially and check representative boundaries instead of exhaustive ones. Wider checks belong to an [own GitLab instance](#in-a-controlled-environment-own-gitlab-instance) or to [unit level](#unit-level-owned-by-the-gitlab-team).
- Observed behaviour that differs from the documentation is recorded as a [finding](#findings) and asserted as it is, not forced to match the documentation.
- CI uses a personal access token, local runs can use OAuth2: an OAuth2 access token expires after about 2 hours and cannot be a static CI secret.
- One end-to-end scenario covers the life cycle, including close and reopen; field-level checks stay in the API tests.
