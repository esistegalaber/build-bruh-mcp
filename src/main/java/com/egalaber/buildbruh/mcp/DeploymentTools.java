package com.egalaber.buildbruh.mcp;

import com.egalaber.buildbruh.mcp.api.DeploymentsApi;
import com.egalaber.buildbruh.mcp.api.ServersApi;
import com.egalaber.buildbruh.mcp.api.model.IDeploymentSearch;
import com.egalaber.buildbruh.mcp.api.model.SortDirection;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.Map;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/** The tools about the Team's servers and what is deployed on them. */
@Component
public class DeploymentTools {

    private final DeploymentsApi deployments;
    private final ServersApi servers;

    public DeploymentTools(DeploymentsApi deployments, ServersApi servers) {
        this.deployments = deployments;
        this.servers = servers;
    }

    @McpTool(
            name = "current_deployment",
            description = "What is deployed on a server now: its latest deployment, with the deployed builds and the "
                    + "deployment's `data`. The server is named as in `list_servers`.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult currentDeployment(
            @McpToolParam(description = "The server's name, as `list_servers` returns it") String serverName) {
        // The generated client URL-encodes the name in the path
        return ApiToolResults.call(
                () -> deployments.currentDeploymentWithResponseSpec(serverName).body(String.class));
    }

    @McpTool(
            name = "search_deployments",
            description = "Search the Team's deployments, newest first, one page at a time. Filter by server and by "
                    + "the deployment's own `data`. Returns `totalElements` and `hasNext` for paging.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult searchDeployments(
            @McpToolParam(description = "Only deployments on this server", required = false) String serverName,
            @McpToolParam(
                            description = "A JSON object the deployment's own `data` must contain, at any depth",
                            required = false)
                    Map<String, Object> data,
            @McpToolParam(description = "Zero-based page", required = false) Integer page,
            @McpToolParam(description = "Results per page", required = false) Integer pageSize,
            @McpToolParam(description = "Deployment attribute to sort by", required = false) String sortAttribute,
            @McpToolParam(description = "Sort direction, ASC or DESC", required = false) SortDirection sortDirection) {
        IDeploymentSearch search = new GivenFieldsOnly()
                .pageSize(pageSize)
                .page(page)
                .sortAttribute(sortAttribute)
                .sortDirection(sortDirection)
                .serverName(serverName)
                .data(data);
        return ApiToolResults.call(
                () -> deployments.searchDeploymentsWithResponseSpec(search).body(String.class));
    }

    @McpTool(
            name = "list_servers",
            description = "The Team's servers (deployment targets): name, nickname, description.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult listServers() {
        return ApiToolResults.call(() -> servers.listServersWithResponseSpec().body(String.class));
    }

    /**
     * The generated search model starts with the API's defaults (page size, sort order, an empty `data`) and writes
     * them out. The tool sends only the arguments it was given and lets the API apply its defaults, so a field left
     * null is left out.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    static final class GivenFieldsOnly extends IDeploymentSearch {}
}
