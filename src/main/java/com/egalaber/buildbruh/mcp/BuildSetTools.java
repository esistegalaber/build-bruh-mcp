package com.egalaber.buildbruh.mcp;

import com.egalaber.buildbruh.mcp.api.BuildSetsApi;
import com.egalaber.buildbruh.mcp.api.model.IBuildTemplate;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/** The tools about the Team's build sets and the builds they select. */
@Component
public class BuildSetTools {

    private final BuildSetsApi buildSets;

    public BuildSetTools(BuildSetsApi buildSets) {
        this.buildSets = buildSets;
    }

    @McpTool(
            name = "list_build_sets",
            description = "All build sets of the Team with their templates (the rules, not the builds they select). "
                    + "Use `resolve_build_set` for the builds.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult listBuildSets() {
        return ApiToolResults.call(
                () -> buildSets.listBuildSetsWithResponseSpec().body(String.class));
    }

    @McpTool(
            name = "list_build_set_names",
            description = "Just the names of the Team's build sets.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult listBuildSetNames() {
        return ApiToolResults.call(
                () -> buildSets.listBuildSetNamesWithResponseSpec().body(String.class));
    }

    @McpTool(
            name = "get_build_set",
            description = "One build set's templates by name: per project, a branch, an optional pinned build number "
                    + "and a `data` filter. Use `resolve_build_set` to see which builds they select.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult getBuildSet(
            @McpToolParam(description = "The build set's name, as `list_build_set_names` returns it") String name) {
        // The generated client URL-encodes the name in the path
        return ApiToolResults.call(
                () -> buildSets.getBuildSetWithResponseSpec(name).body(String.class));
    }

    @McpTool(
            name = "resolve_build_set",
            description = "The builds a named build set selects right now, one per project: the pinned build, or the "
                    + "latest build of the branch whose `data` matches. Projects with no match are left out.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult resolveBuildSet(
            @McpToolParam(description = "The build set's name, as `list_build_set_names` returns it") String name) {
        return ApiToolResults.call(
                () -> buildSets.resolveBuildSetWithResponseSpec(name).body(String.class));
    }

    @McpTool(
            name = "preview_build_templates",
            description = "Try out build templates without saving anything: returns the builds they would select now, "
                    + "like `resolve_build_set` for a set that doesn't exist.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult previewBuildTemplates(
            @McpToolParam(description = "The templates to try out, one per project, as in `get_build_set`")
                    List<BuildTemplateInput> templates) {
        // A set keeps the API's contract; the linked one keeps the order the assistant gave
        Set<IBuildTemplate> body = new LinkedHashSet<>();
        if (templates != null) {
            templates.forEach(template -> body.add(template.toApiModel()));
        }
        return ApiToolResults.call(
                () -> buildSets.resolveBuildTemplatesWithResponseSpec(body).body(String.class));
    }

    /**
     * A build template as the assistant gives it: the contract's {@code IBuildTemplate} without the read-only id. No
     * field is required in the schema: a missing project or branch is the API's error, not a second set of rules here.
     */
    public record BuildTemplateInput(
            @JsonProperty(required = false)
            @JsonPropertyDescription("The project's name, as `list_projects` returns it")
            String project,

            @JsonProperty(required = false) @JsonPropertyDescription("The branch's name")
            String branch,

            @JsonProperty(required = false)
            @JsonPropertyDescription("Pin this build number; leave out for the latest build of the branch")
            Long buildNumber,

            @JsonProperty(required = false)
            @JsonPropertyDescription(
                    "A JSON object the build's own `data` must contain, at any depth; leave out for any build")
            Map<String, Object> data) {

        IBuildTemplate toApiModel() {
            return new GivenFieldsOnly()
                    .project(project)
                    .branch(branch)
                    .buildNumber(buildNumber)
                    .data(data);
        }
    }

    /**
     * The generated model starts with an empty `data` and writes it out. The tool sends only the fields it was given,
     * so a field left null is left out and the API applies its own defaults.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    static final class GivenFieldsOnly extends IBuildTemplate {}
}
