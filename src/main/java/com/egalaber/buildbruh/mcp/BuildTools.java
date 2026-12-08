package com.egalaber.buildbruh.mcp;

import com.egalaber.buildbruh.mcp.api.BuildNumbersApi;
import com.egalaber.buildbruh.mcp.api.BuildsApi;
import com.egalaber.buildbruh.mcp.api.SearchDataApi;
import com.egalaber.buildbruh.mcp.api.StatsApi;
import com.egalaber.buildbruh.mcp.api.model.IBuildSearch;
import com.egalaber.buildbruh.mcp.api.model.SortDirection;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.Map;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/** The tools about the Team's builds, build numbers, counts and known project and branch names. */
@Component
public class BuildTools {

    private final BuildsApi builds;
    private final BuildNumbersApi buildNumbers;
    private final StatsApi stats;
    private final SearchDataApi searchData;

    public BuildTools(BuildsApi builds, BuildNumbersApi buildNumbers, StatsApi stats, SearchDataApi searchData) {
        this.builds = builds;
        this.buildNumbers = buildNumbers;
        this.stats = stats;
        this.searchData = searchData;
    }

    @McpTool(
            name = "get_build",
            description = "Get one build by its id, with its full `data`. Use `search_builds` to find a build by "
                    + "project, branch or number.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult getBuild(@McpToolParam(description = "The build's id") Long buildId) {
        return ApiToolResults.call(
                () -> builds.getBuildWithResponseSpec(buildId).body(String.class));
    }

    @McpTool(
            name = "search_builds",
            description = "Search the Team's builds, newest first, one page at a time. Filter by project, branch, "
                    + "build number range (exclusive bounds) and by `data` content. Returns `totalElements` and "
                    + "`hasNext` for paging.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult searchBuilds(
            @McpToolParam(description = "Only builds of this project", required = false) String project,
            @McpToolParam(description = "Only builds of this branch", required = false) String branch,
            @McpToolParam(description = "Only build numbers greater than this (exclusive)", required = false)
                    Long minBuildNumber,
            @McpToolParam(description = "Only build numbers less than this (exclusive)", required = false)
                    Long maxBuildNumber,
            @McpToolParam(
                            description = "A JSON object the build's `data` must contain, at any depth, with exact "
                                    + "values",
                            required = false)
                    Map<String, Object> data,
            @McpToolParam(description = "Zero-based page", required = false) Integer page,
            @McpToolParam(description = "Results per page", required = false) Integer pageSize,
            @McpToolParam(description = "Build attribute to sort by", required = false) String sortAttribute,
            @McpToolParam(description = "Sort direction, ASC or DESC", required = false) SortDirection sortDirection) {
        IBuildSearch search = new GivenFieldsOnly()
                .pageSize(pageSize)
                .page(page)
                .sortAttribute(sortAttribute)
                .sortDirection(sortDirection)
                .project(project)
                .branch(branch)
                .minBuildNumber(minBuildNumber)
                .maxBuildNumber(maxBuildNumber)
                .data(data);
        return ApiToolResults.call(
                () -> builds.searchBuildsWithResponseSpec(search).body(String.class));
    }

    @McpTool(
            name = "current_build_number",
            description = "The latest build number handed out for a project and branch (0 if none yet). It changes "
                    + "nothing.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult currentBuildNumber(
            @McpToolParam(description = "The project's name") String project,
            @McpToolParam(description = "The branch's name") String branch) {
        // The generated client URL-encodes both names in the path
        return ApiToolResults.call(() ->
                buildNumbers.currentBuildNumberWithResponseSpec(project, branch).body(String.class));
    }

    @McpTool(
            name = "get_stats",
            description = "Counts of the Team's projects, branches and builds.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult getStats() {
        return ApiToolResults.call(() -> stats.getStatsWithResponseSpec().body(String.class));
    }

    @McpTool(
            name = "list_project_branches",
            description = "The active projects and their branch names. Use it to find valid project and branch names "
                    + "for other tools. For inactive projects and ids, use `list_projects`.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpSchema.CallToolResult listProjectBranches() {
        return ApiToolResults.call(
                () -> searchData.getSearchDataWithResponseSpec().body(String.class));
    }

    /**
     * The generated search model starts with the API's defaults (page size, sort order, an empty `data`) and writes
     * them out. The tool sends only the arguments it was given and lets the API apply its defaults, so a field left
     * null is left out.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    static final class GivenFieldsOnly extends IBuildSearch {}
}
