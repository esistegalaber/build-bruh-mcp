# build-bruh-mcp

[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=esistegalaber_build-bruh-mcp&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=esistegalaber_build-bruh-mcp)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=esistegalaber_build-bruh-mcp&metric=coverage)](https://sonarcloud.io/summary/new_code?id=esistegalaber_build-bruh-mcp)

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

## Prompts

| Prompt | Arguments | What |
|---|---|---|
| `setup_pipeline` | `project`, `ci` (both optional) | Guides the assistant through setting up a CI pipeline with the `bruh` command-line client: install, `BRUH_URL` and `BRUH_TOKEN` (a CI secret), registering builds, merging data, recording deployments, exit codes. The assistant looks up the Team's real project, server and build set names with the tools above, and asks which CI system you use when `ci` is missing |

In Claude Code, pick it as `/mcp__build-bruh__setup_pipeline` (the server name from `claude mcp add`, see "Connect a client"), optionally with the arguments. The prompt is static text from `src/main/resources/prompts/setup-pipeline.md`; it calls no API. The text restates the commands of [build-bruh-cli](https://github.com/esistegalaber/build-bruh-cli): update it when one of them changes.

## Tech stack

Spring Boot 4.2 (Java 25), Spring AI 2.1 (MCP server, `STATELESS` protocol, WebMVC), the API's Java client
`com.egalaber.buildbruh:build-bruh-client` (released by build-bruh-contract). Tests are Spock specs (Groovy).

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
./mvnw verify     # runs the specs, checks the formatting, writes target/site/jacoco
```

## Run

```shell
BRUH_API_URL=http://localhost:8080 SERVER_PORT=8081 ./mvnw spring-boot:run
```

The API's default port is 8080 too, so give the MCP server another one when both run locally. Health:
`GET /actuator/health` (open, like everything outside `/mcp`).

## Run as Docker service

Published images are on GHCR, public, no login needed:

```shell
docker pull ghcr.io/esistegalaber/build-bruh-mcp:latest   # the newest release (also X.Y.Z and X.Y)
docker pull ghcr.io/esistegalaber/build-bruh-mcp:main     # the last commit merged to main (also sha-<7>)
```

Images are published by `release.yml` for release tags (`X.Y.Z`, `X.Y` and `latest`) and for every push to `main` (`main`
and `sha-<7>`); a run started by hand on `main` (`gh workflow run release.yml -R esistegalaber/build-bruh-mcp`) re-publishes
them. PRs run the checks only and publish nothing. An image is built only after every check of the run passed (specs, the
security scan) and its Trivy scan passed, and it packs the jar that run tested; a tag's jar carries `X.Y.Z`. The images
are amd64 only. Each release run (a tag, a push to `main` or a hand-started run on `main`) also registers its build in Build Bruh, with the image reference as `artifact`.

```shell
docker run -d --read-only --tmpfs /tmp -p 8090:8080 \
  -e BRUH_API_URL=http://<api-host>:8080 \
  ghcr.io/esistegalaber/build-bruh-mcp:latest
```

The image contains no API address: pass it with `BRUH_API_URL`, without it the server doesn't start. It runs as a
non-root user (`65532`) on a distroless Java 25 base without a shell, and works with a read-only root filesystem when
`/tmp` is writable (`--tmpfs /tmp`). JVM memory follows the container's limit (`-XX:MaxRAMPercentage=75`); override it
with `-e JAVA_TOOL_OPTIONS=...`. The workspace's `docker compose up -d` runs it next to the API and the UI as the
service `mcp`, on `http://localhost:8090/mcp` (`MCP_TAG` picks the image, `MCP_PORT` the host port).

### Local image from your own build

The one Dockerfile packs `target/build-bruh-mcp-*.jar` and compiles nothing, so build the jar first
(`.dockerignore` lets only the jar into the build context). The image is for your machine's architecture, tagged
`ghcr.io/esistegalaber/build-bruh-mcp:local`, which the workspace's `compose.local.yaml` runs:

```shell
./mvnw package -DskipTests && docker build -t ghcr.io/esistegalaber/build-bruh-mcp:local .
```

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

## The API client

The server calls the API with `com.egalaber.buildbruh:build-bruh-client` (packages `com.egalaber.buildbruh.client`, `.client.model`, `.client.invoker`), the Java client that build-bruh-contract releases with the contract. The pom pins it in one place, the property `build-bruh-client.version`; Dependabot ignores it, so a bump after a contract release is by hand. The client brings Spring Web, Jackson 3 and `jakarta.annotation-api` with the versions of this project's Spring Boot parent.

GitHub Packages needs a token even to read, so set it up once. A personal access token with `read:packages`, as a server with the id `github` in `~/.m2/settings.xml` (the id of the one repository in the pom, `https://maven.pkg.github.com/esistegalaber/build-bruh-contract`):

```xml
<settings>
  <servers>
    <server>
      <id>github</id>
      <username>YOUR_GITHUB_LOGIN</username>
      <password>THE_TOKEN</password>
    </server>
  </servers>
</settings>
```

- **A local client:** run `./mvnw install` in build-bruh-contract, then build here with the same version from `~/.m2`, or with another one: `./mvnw verify -Dbuild-bruh-client.version=<version>`.
- **A release candidate:** a PR that needs an unreleased contract sets the property to `X.Y.Z-rc.N` (an rc published by build-bruh-contract) and moves it to `X.Y.Z` before the merge.

CI resolves the client with the repo secret `PACKAGES_TOKEN`, a classic PAT with `read:packages`: Maven packages are scoped to their own repo, so this repo's `GITHUB_TOKEN` can't read them. The Dockerfile only packs a built jar, so `docker build .` needs no credentials.

## Coverage

`./mvnw verify` writes the JaCoCo report to `target/site/jacoco/` (`jacoco.xml` and HTML; open `index.html`). Every run of the `build` job in `check.yml` shows the total line and branch coverage as a table on its summary page and uploads the HTML report as the artifact `coverage-report` (kept 30 days); these two steps are local to this repo.

### Coverage gate

On every PR and every push to `main`, the `build` job also runs the Coverage gate stage, [diff-cover](https://github.com/Bachmann1234/diff_cover) on `jacoco.xml`, and fails when **less than 80% of the changed lines** in `src/main/java` are covered. Only lines JaCoCo measures count: specs, resources and the pom don't, and a change without such lines passes. The changed lines are those of the range the run covers: a push's `before..after`, `origin/main` on a new branch or when `before` is all zeros, a PR's base to head. The figure and each file's uncovered lines are on the run's summary page, pass or fail.

Run it locally after `./mvnw verify`, with your changes committed (it compares the commits against the ref):

```shell
pipx run --spec diff-cover==<version> diff-cover target/site/jacoco/jacoco.xml \
  --src-roots src/main/java --compare-branch origin/main --fail-under 80
```

The stage sets the diff-cover version, which Dependabot doesn't update; use the same version here (the stage's README in [build-bruh-workflows](https://github.com/esistegalaber/build-bruh-workflows) names it).

## Security checks

Every PR and every push to `main` runs three checks in CI (a push through `release.yml`, which calls `check.yml`). Semgrep and gitleaks run in the `security` job of `check.yml` (the Security stage); Trivy `fs` runs in its `build` job (the Dependency scan stage), after a successful `./mvnw -B verify`, so it resolves the pom's parents, BOMs and dependencies from the local Maven repository (`~/.m2`) that the build filled and doesn't ask Maven Central (which rate-limits with a 429):

| Check | What | Fails the run on |
|---|---|---|
| Semgrep CE | the code in `src/main` (free rules `p/default` and `p/java`) | a finding of severity ERROR |
| gitleaks | the commits of the run: a push's `before..after`, a PR's base to head, `origin/main` on a new branch | any secret |
| Trivy `fs` | the Maven dependencies in `pom.xml` | a HIGH or CRITICAL finding that has a fix |

The Image stage's Trivy scan (`release.yml`: release tags, pushes to `main` and hand-started runs on `main`) covers the base image's OS packages. Dependabot proposes updates for GitHub Actions, Maven dependencies and the Docker base images.

A false positive is suppressed only through the tool's ignore file in the repo root (`.semgrepignore`, `.gitleaksignore`, `.trivyignore`), and every entry carries a comment that says why. Run a check locally with its Docker image, for example `docker run --rm -v "$PWD:/repo" ghcr.io/gitleaks/gitleaks:v8.30.1 git /repo`.

## CI

CI is built from the shared stages of [build-bruh-workflows](https://github.com/esistegalaber/build-bruh-workflows) (its README lists each stage and its inputs), plus the coverage summary and the HTML coverage report, the two steps only this repo needs. Every stage only calls this repo's own commands, so each build, test and check also runs locally without that repo. The stages are pinned to a release by its full commit SHA (`# vX.Y.Z` names the version); Dependabot's `github-actions` updates bump the pin. Tool versions (Trivy, gitleaks, Semgrep, actionlint, zizmor, diff-cover) are set only there.

The build reads `build-bruh-client` from GitHub Packages with the Actions secret `PACKAGES_TOKEN` (`check.yml` takes it as an optional `workflow_call` secret; `release.yml` passes it on), and Dependabot's `maven` run with the Dependabot secret of the same name through the `github-packages` registry in `.github/dependabot.yml`: one classic PAT with `read:packages`, stored as both (Settings → Secrets and variables → Actions and Dependabot). Dependabot never proposes a client bump.

| Workflow | Runs on | What |
|---|---|---|
| `check.yml` | PRs (and called by `release.yml`) | `build`: the Maven build (`./mvnw -B verify`, uploads the jar as `app-jar`), Dependency scan, Coverage gate, Sonar, the coverage summary and report; `security`: the Security stage; `workflow-lint`: the Workflow lint stage |
| `release.yml` | `vX.Y.Z` tags, pushes to `main`, hand-started runs on `main` | `check.yml` (with the `SONAR_TOKEN` secret passed on), then the Image stage with `publish: true`, which packs the jar that run tested (see [Run as Docker service](#run-as-docker-service)), then the Register build stage, which registers the build in Build Bruh (Actions secret `BRUH_TOKEN`, a Team token `build-bruh-mcp`; only warns when Build Bruh fails) |
| `ghcr-cleanup.yml` | weekly, by hand | the Image cleanup stage |

A new push to a PR cancels its running `check.yml`. There is no image smoke test in CI. Only `release.yml` holds `packages: write`.

## SonarCloud

The `build` job runs the Sonar stage after the Coverage gate: `./mvnw -B sonar:sonar` sends the analysis, with the JaCoCo report the build wrote, to the SonarCloud project [`esistegalaber_build-bruh-mcp`](https://sonarcloud.io/project/overview?id=esistegalaber_build-bruh-mcp) (the `sonar.*` properties are in `pom.xml`). It runs on pushes to `main` (in `release.yml`'s checks, which pass the token) and on PRs, and does nothing, without failing the job, on release tags (each tag would become a Sonar branch), without the Actions secret `SONAR_TOKEN` (Dependabot PRs get no secrets) and while the repo is private (SonarCloud's free plan covers public repos only). Sonar's quality gate is informational: it is not a required check, and the [Coverage gate](#coverage-gate) stays the check that blocks a merge, next to the [security checks](#security-checks). SonarCloud's Automatic Analysis must stay off, because it clashes with this analysis.

## Formatting

`./mvnw spotless:apply` formats the Java (palantir-java-format) and the Groovy specs; `verify` fails on unformatted files.

## License

MIT, see `LICENSE`, from the release after `v0.9.0` on. Up to `v0.9.0` the licence is AGPL-3.0-only.
