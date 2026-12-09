# build-bruh-mcp

An [MCP](https://modelcontextprotocol.io) server for [Build Bruh](https://github.com/esistegalaber/build-bruh-api): it
lets an AI assistant look things up in a Build Bruh instance, with a Team's token. It speaks MCP over Streamable HTTP
at `/mcp`, statelessly (no session), and calls the Build Bruh API with the token its client sends.

**Tools:**

| Tool | What it returns |
|---|---|
| `list_projects` | All projects of the Team with their branches, inactive ones included |
| `current_deployment` | What is deployed on a server now: its latest deployment, with the deployed builds and its `data` |
| `search_deployments` | The Team's deployments, newest first, one page at a time; filter by server and by the deployment's `data` |
| `list_servers` | The Team's servers: name, nickname, description |
| `list_build_sets` | All build sets of the Team with their templates (the rules, not the builds they select) |
| `list_build_set_names` | Just the names of the Team's build sets |
| `get_build_set` | One build set's templates by name |
| `resolve_build_set` | The builds a named build set selects right now, one per project |
| `preview_build_templates` | The builds ad-hoc templates would select now, like `resolve_build_set` for a set that doesn't exist; saves nothing |
| `get_build` | One build by its id, with its full `data` |
| `search_builds` | The Team's builds, newest first, one page at a time; filter by project, branch, build number range (exclusive bounds) and `data` |
| `current_build_number` | The latest build number handed out for a project and branch (0 if none yet); changes nothing |
| `get_stats` | Counts of the Team's projects, branches and builds |
| `list_project_branches` | The active projects and their branch names |

Every tool is read-only and returns the API's JSON as text.

## Tech stack

Spring Boot 4.2 (Java 25), Spring AI 2.1 (MCP server, `STATELESS` protocol, WebMVC), a client generated from the API's
contract by openapi-generator. Tests are Spock specs (Groovy).

## Configuration

| Variable | Property | What | Default |
|---|---|---|---|
| `BRUH_API_URL` | `bruh.api-url` | Root URL of the Build Bruh API, e.g. `http://localhost:8080` | none, required: without it the server doesn't start and says so |
| `SERVER_PORT` | `server.port` | Port of this server | `8080` |

The API is called with 5 s to connect and 30 s to answer, and nothing is retried.

## Build and test

JDK 25 is needed (`.sdkmanrc`: `sdk env`). The specs need no Docker and no database: the server boots on a random port
and a WireMock stub plays the API.

```shell
./mvnw verify     # generates the client, runs the specs, checks the formatting, writes target/site/jacoco
```

## Run

```shell
BRUH_API_URL=http://localhost:8080 SERVER_PORT=8081 ./mvnw spring-boot:run
```

The API's default port is 8080 too, so give the MCP server another one when both run locally. Health:
`GET /actuator/health` (open, like everything outside `/mcp`).

## Connect a client

Create a Team token on the Tokens page of the Build Bruh UI (signed in as a member of the Team); the secret is shown once.
Then point an MCP client at `/mcp` and send the token as `Authorization: Bearer bruh_...`. For Claude Code:

```shell
claude mcp add --transport http build-bruh http://localhost:8081/mcp --header "Authorization: Bearer $BRUH_TOKEN"
```

- **No token, or one that isn't `bruh_` plus 43 base64url characters:** `401`, and the API isn't called. There is no
  `WWW-Authenticate` header, because there is no OAuth.
- **A token the API doesn't know or has revoked:** the tool returns an error with the API's message.
- **Other errors:** a `4xx` of the API becomes a tool error with its message; a `5xx` or a connection failure
  `Build Bruh API unavailable: ...`.
- The token is forwarded to the API as it came and is never logged.

## The API contract copy

`src/main/resources/openapi/build-bruh-api.yaml` is a copy of the API's contract (`build-bruh-api/src/main/resources/openapi/build-bruh-api.yaml`).
The client and its models are generated from it into `target/generated-sources` on every build; nothing generated is
committed. Never edit the copy by hand. After a contract change merges in build-bruh-api, refresh it:

```shell
cp ../build-bruh-api/src/main/resources/openapi/build-bruh-api.yaml src/main/resources/openapi/
./mvnw verify
```

## Coverage

`./mvnw verify` writes the JaCoCo report to `target/site/jacoco/` (`jacoco.xml` and HTML; open `index.html`). The generated API client (`com.egalaber.buildbruh.mcp.api`) is excluded from it, so the totals cover the hand-written code only. Every run of the `build` job shows the total line and branch coverage as a table on its summary page and uploads the HTML report as the artifact `coverage-report` (kept 30 days).

### Coverage gate

On every push and PR, the `build` job also runs [diff-cover](https://github.com/Bachmann1234/diff_cover) on `jacoco.xml` and fails when **less than 80% of the changed lines** in `src/main/java` are covered. Only lines JaCoCo measures count: specs, resources, the pom and generated sources don't, and a change without such lines passes. The changed lines are those of the range the run covers: a push's `before..after`, `origin/main` on a new branch or when `before` is all zeros, a PR's base to head. Hand-started runs skip the gate (they still show the report). The figure and each file's uncovered lines are on the run's summary page, pass or fail.

Run it locally after `./mvnw verify`, with your changes committed (it compares the commits against the ref):

```shell
pipx run --spec diff-cover==12.0.0 diff-cover target/site/jacoco/jacoco.xml \
  --src-roots src/main/java --compare-branch origin/main --fail-under 80
```

The version is pinned in `build.yml`; Dependabot doesn't update it, so bump it by hand (here too).

## Security checks

Every push and PR runs three checks in CI. Semgrep and gitleaks run in the `security` job of `build.yml`; Trivy `fs` runs in the `build` job, after a successful `./mvnw -B verify`, so it resolves the pom's parents, BOMs and dependencies from the local Maven repository (`~/.m2`) that the build filled and doesn't ask Maven Central (which rate-limits with a 429):

| Check | What | Fails the run on |
|---|---|---|
| Semgrep CE | the code in `src/main` (free rules `p/default` and `p/java`) | a finding of severity ERROR |
| gitleaks | the commits of the run: a push's `before..after`, a PR's base to head, `origin/main` on a new branch; the checkout on hand-started runs | any secret |
| Trivy `fs` | the Maven dependencies in `pom.xml` | a HIGH or CRITICAL finding that has a fix |

The MCP server has no image, so Trivy `fs` is the only dependency scan. Dependabot proposes updates for GitHub Actions and Maven dependencies.

A false positive is suppressed only through the tool's ignore file in the repo root (`.semgrepignore`, `.gitleaksignore`, `.trivyignore`), and every entry carries a comment that says why. Run a check locally with its Docker image, for example `docker run --rm -v "$PWD:/repo" ghcr.io/gitleaks/gitleaks:v8.30.1 git /repo`.

## Formatting

`./mvnw spotless:apply` formats the Java (palantir-java-format) and the Groovy specs; `verify` fails on unformatted files.

## License

AGPL-3.0-only, see `LICENSE`.
