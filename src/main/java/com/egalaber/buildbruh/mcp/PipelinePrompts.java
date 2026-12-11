package com.egalaber.buildbruh.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpPrompt;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** The prompts that guide an assistant through setting up a pipeline with `bruh`. */
@Component
public class PipelinePrompts {

    static final String TEMPLATE = "prompts/setup-pipeline.md";

    static final String NO_PROJECT =
            "not given: find it with the tool `list_projects` and ask me which project the pipeline is for";
    static final String NO_CI = "not given: ask me which CI system I use (GitHub Actions, GitLab CI, Jenkins, ...)";

    private final String template;

    public PipelinePrompts() {
        try (var in = new ClassPathResource(TEMPLATE).getInputStream()) {
            this.template = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + TEMPLATE, e);
        }
    }

    @McpPrompt(
            name = "setup_pipeline",
            description =
                    "Guides the assistant through setting up a CI pipeline that uses the bruh command-line client: "
                            + "install, configuration, registering builds, merging data, recording deployments and exit codes. "
                            + "Static guidance: it calls no API; the assistant looks up the Team's real names with the tools.")
    public McpSchema.GetPromptResult setupPipeline(
            @McpArg(name = "project", description = "The project the pipeline is for", required = false) String project,
            @McpArg(
                            name = "ci",
                            description = "The CI system, e.g. GitHub Actions, GitLab CI, Jenkins",
                            required = false)
                    String ci) {
        String text =
                template.replace("{{project}}", orElse(project, NO_PROJECT)).replace("{{ci}}", orElse(ci, NO_CI));
        return new McpSchema.GetPromptResult(
                "Set up a CI pipeline with bruh",
                List.of(new McpSchema.PromptMessage(McpSchema.Role.USER, new McpSchema.TextContent(text))));
    }

    private static String orElse(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.strip();
    }
}
