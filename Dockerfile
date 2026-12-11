# syntax=docker/dockerfile:1

# Packs the jar that ./mvnw package built (in CI, the jar the run tested); nothing is compiled here. Build it first:
#   ./mvnw package -DskipTests && docker build -t ghcr.io/esistegalaber/build-bruh-mcp:local .
# The jar's version is set when it is built (-Drevision=X.Y.Z), not here.

# Extract stage: splits the jar into layers with the same distroless Java 25 the image runs on, so no other JDK or
# shell is needed. /tmp is writable for the nonroot user. Pinned by digest; Dependabot updates it.
FROM gcr.io/distroless/java25-debian13:nonroot@sha256:1824306a43ade0e23658a606e8b6bd4422778a5e5d437cfc7c4035dce32396ca AS extract
WORKDIR /tmp
COPY target/build-bruh-mcp-*.jar application.jar
RUN ["/usr/bin/java", "-Djarmode=tools", "-jar", "application.jar", "extract", "--layers", "--destination", "extracted"]

# Runtime stage: distroless Java 25, no shell, no package manager, JRE only. Pinned by digest; Dependabot updates it.
FROM gcr.io/distroless/java25-debian13:nonroot@sha256:1824306a43ade0e23658a606e8b6bd4422778a5e5d437cfc7c4035dce32396ca
LABEL org.opencontainers.image.source="https://github.com/esistegalaber/build-bruh-mcp" \
      org.opencontainers.image.description="Build Bruh MCP server: lets an AI assistant read a Team's data with its Team token" \
      org.opencontainers.image.licenses="AGPL-3.0-only"
WORKDIR /app
# One layer each, least to most often changed: a code change doesn't re-ship the dependencies
COPY --from=extract /tmp/extracted/dependencies/ ./
COPY --from=extract /tmp/extracted/spring-boot-loader/ ./
COPY --from=extract /tmp/extracted/snapshot-dependencies/ ./
COPY --from=extract /tmp/extracted/application/ ./
# distroless's nonroot user, numeric so that Kubernetes' runAsNonRoot can verify it
USER 65532:65532
# JVM memory follows the container's limit; override at run time with -e JAVA_TOOL_OPTIONS=...
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["/usr/bin/java", "-jar", "/app/application.jar"]
