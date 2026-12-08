package com.egalaber.buildbruh.mcp;

import com.egalaber.buildbruh.mcp.api.ProjectsApi;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

/** The tools about the Team's projects. */
@Component
public class ProjectTools {

    private final ProjectsApi projects;

    public ProjectTools(ProjectsApi projects) {
        this.projects = projects;
    }

    @McpTool(
            name = "list_projects",
            description = "Lists all projects of the Team with their branches, inactive ones included. "
                    + "Each project has an id, a name, an active flag and its branches (id, name, active flag). "
                    + "Use it to find the exact project and branch names other Build Bruh tools ask for.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult listProjects() {
        // The API's JSON as it comes, not a model serialized again
        return ApiToolResults.call(() -> projects.listProjectsWithResponseSpec().body(String.class));
    }
}
