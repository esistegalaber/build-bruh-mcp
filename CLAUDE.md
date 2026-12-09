# CLAUDE.md

Spring Boot 4.2 (Java 25) MCP server for the Build Bruh API, on Spring AI 2.1 (`STATELESS` protocol, WebMVC, endpoint `/mcp`). Tests are Spock specs (Groovy). Build, test, run and connect a client: see `README.md`.

Package `com.egalaber.buildbruh.mcp`: `TeamTokenFilter` (the 401 on `/mcp`), `ForwardAuthorizationInterceptor` + `ApiClientConfig` (the API client), `ProjectTools`, `DeploymentTools`, `BuildSetTools`, `BuildTools` (`@McpTool` methods), `ApiToolResults` (maps API outcomes to tool results).

## Gotchas

- **The API client is generated, never committed.** `src/main/resources/openapi/build-bruh-api.yaml` is a copy of the API's contract: never edit it by hand, refresh it after a contract change merges in build-bruh-api (README). openapi-generator (`java`, `restclient`, `useSpringBoot4`, `useJackson3`) writes the client and models (`com.egalaber.buildbruh.mcp.api`) into `target/generated-sources` at `generate-sources`. The generator makes classes, not records.
- **The token travels on the request thread.** `ForwardAuthorizationInterceptor` reads the `Authorization` header of the current servlet request via `RequestContextHolder`, which only works because a SYNC tool runs on that thread. Don't move a tool's API call to another thread (an executor, a reactive chain). Without a request or header the call fails rather than leaves bare.
- **Never log the token.** No log line, exception message or tool result may carry the `Authorization` header; `TokenNeverLoggedSpec` checks it with DEBUG on. The filter only checks the format: whether a token is known is the API's answer.
- **No `WWW-Authenticate` on the 401:** MCP clients take it as the start of OAuth discovery, and there is no OAuth.
- **Every tool wraps its API call in `ApiToolResults.call`** and returns the API's JSON as it came (the `WithResponseSpec` method of the generated API with `body(String.class)`), so errors are tool errors (`isError`), never data. Nothing is retried: the API client is Apache HttpClient with automatic retries off, because the JDK's client re-sends a GET after a reset.
- **`bruh.api-url` is required** (`BruhProperties` refuses to start without it, naming `BRUH_API_URL`).
- **Specs boot the server on a random port** and talk to it with the MCP Java SDK client; the API is one WireMock server for the whole test JVM (`MockApi`).
- **Suppress a false positive only in the tool's ignore file** (`.semgrepignore`, `.gitleaksignore`, `.trivyignore`), each entry with a comment that says why. CI's `security` job (a shared stage) runs Semgrep and gitleaks, the `build` job Trivy `fs` after `verify` (README, "Security checks").
- **New `src/main/java` lines need 80% coverage:** `check.yml`'s `build` job fails a push or PR whose changed lines are less covered (the shared Coverage gate stage, diff-cover on the JaCoCo report; README, "Coverage gate"). The generated client is excluded from the report.
- **CI is the shared stages of build-bruh-workflows,** pinned by commit SHA in `check.yml` (pushes, PRs), `release.yml` (tags, hand-started `main` runs: the image) and `ghcr-cleanup.yml`; no tool version is set here, and the only local CI steps are the coverage summary and the HTML coverage report (README, "CI"). A stage's change reaches this repo by bumping the pin. The workflows are linted by the Workflow lint stage (actionlint, zizmor; settings, if any, in `.github/zizmor.yml`).
- **One Dockerfile, and it compiles nothing:** it packs `target/build-bruh-mcp-*.jar` (the jar CI's run tested). Build the jar first; a local image is `./mvnw package -DskipTests && docker build -t ghcr.io/esistegalaber/build-bruh-mcp:local .`. The pom's version is `${revision}`, set by the Maven build stage from the release tag.
- **Run `./mvnw spotless:apply` before committing Java or Groovy changes.** `verify` fails on unformatted files, and on wildcard imports in Java, which `spotless:apply` can't fix: replace them by hand.
