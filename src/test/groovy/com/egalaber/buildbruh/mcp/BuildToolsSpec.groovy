package com.egalaber.buildbruh.mcp

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse
import static com.github.tomakehurst.wiremock.client.WireMock.get
import static com.github.tomakehurst.wiremock.client.WireMock.post
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo

import com.github.tomakehurst.wiremock.verification.LoggedRequest
import groovy.json.JsonOutput
import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.spec.McpSchema

/** The build tools over Streamable HTTP with a Team token. */
class BuildToolsSpec extends BaseMcpSpec {

    static final List<String> TOOLS = [
            'get_build', 'search_builds', 'current_build_number', 'get_stats', 'list_project_branches']

    /** A build as the API returns it (IBuild), with nested data. */
    static final Map BUILD = [
            id         : 42,
            project    : 'backend',
            branch     : 'main',
            buildNumber: 17,
            data       : [git: [sha: '3f2c1ab', branch: 'main'], qa: 'passed', tags: ['a', 'b']],
    ]

    /** A page of build search results as the API returns it (IBuildSearchResult). */
    static final Map PAGE = [
            data         : [BUILD, BUILD + [id: 43, buildNumber: 18]],
            page         : 0,
            totalElements: 2,
            totalPages   : 1,
            hasNext      : false,
            hasPrevious  : false,
    ]

    /** The counters as the API returns them (IBuildBruhStats). */
    static final Map STATS = [numberOfProjects: 4, numberOfBranches: 12, numberOfBuilds: 57]

    /** The search form values as the API returns them (ISearchData). */
    static final Map SEARCH_DATA = [
            projectNames   : ['backend', 'frontend'],
            projectBranches: [backend: ['main', 'feature-x'], frontend: ['main']],
    ]

    static final Map BUILD_NUMBER = [project: 'backend', branch: 'main', buildNumber: 17]

    static final Map UNAUTHORIZED = [key: 'unauthorized', description: 'Generic description', message: 'Unknown or revoked token']

    // TC1
    def "The five build tools are offered, read-only and with a description"() {
        when:
        List<McpSchema.Tool> offered = client().listTools().tools()

        then:
        TOOLS.every { name ->
            McpSchema.Tool tool = offered.find { it.name() == name }
            tool != null && tool.annotations().readOnlyHint() == true && tool.description() != null && !tool.description().isBlank()
        }
    }

    // TC2
    def "get_build returns the API's build unchanged"() {
        given:
        stubGet('/api/v1/builds/42', 200, BUILD)

        when:
        McpSchema.CallToolResult result = call(client(), 'get_build', [buildId: 42])

        then:
        result.isError() != true
        result.content().size() == 1
        json(textOf(result)) == json(JsonOutput.toJson(BUILD))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == '/api/v1/builds/42'
        MockApi.requests().first().getHeader('Authorization') == 'Bearer ' + TOKEN
    }

    // TC3
    def "get_build turns an API 404 into a tool error with the API's message"() {
        given:
        stubGet('/api/v1/builds/42', 404, [key: 'not-found', description: 'Generic description',
                                           message: 'No Build found for id=42'])

        when:
        McpSchema.CallToolResult result = call(client(), 'get_build', [buildId: 42])

        then:
        result.isError() == true
        textOf(result).contains('No Build found for id=42')
        !textOf(result).startsWith('Build Bruh API unavailable')
    }

    // TC4
    def "search_builds posts exactly the given filters and returns the API's page unchanged"() {
        given:
        stubPost('/api/v1/builds/search', 200, PAGE)

        when:
        McpSchema.CallToolResult result = call(client(), 'search_builds',
                [project: 'backend', branch: 'main', minBuildNumber: 10, data: [qa: 'passed'], pageSize: 5])

        then:
        result.isError() != true
        result.content().size() == 1
        json(textOf(result)) == json(JsonOutput.toJson(PAGE))

        and: 'one request with a body of exactly the five given fields'
        MockApi.requests().size() == 1
        LoggedRequest sent = MockApi.requests().first()
        sent.method.value() == 'POST'
        sent.url == '/api/v1/builds/search'
        sent.getHeader('Authorization') == 'Bearer ' + TOKEN
        json(sent.bodyAsString) == [project: 'backend', branch: 'main', minBuildNumber: 10, data: [qa: 'passed'], pageSize: 5]
    }

    // TC5
    def "search_builds with no arguments posts an empty object"() {
        given:
        stubPost('/api/v1/builds/search', 200, PAGE)

        when:
        McpSchema.CallToolResult result = call(client(), 'search_builds', [:])

        then:
        result.isError() != true
        json(textOf(result)) == json(JsonOutput.toJson(PAGE))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == '/api/v1/builds/search'
        json(MockApi.requests().first().bodyAsString) == [:]
    }

    // TC6
    def "current_build_number returns the API's answer for the project and branch"() {
        given:
        stubGet('/api/v1/build-numbers/current/backend/main', 200, BUILD_NUMBER)

        when:
        McpSchema.CallToolResult result = call(client(), 'current_build_number', [project: 'backend', branch: 'main'])

        then:
        result.isError() != true
        result.content().size() == 1
        json(textOf(result)) == json(JsonOutput.toJson(BUILD_NUMBER))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == '/api/v1/build-numbers/current/backend/main'
        MockApi.requests().first().getHeader('Authorization') == 'Bearer ' + TOKEN
    }

    // TC6
    def "current_build_number URL-encodes a branch with a slash in the path"() {
        given:
        stubGet('/api/v1/build-numbers/current/backend/feature%2Fx', 200, BUILD_NUMBER + [branch: 'feature/x'])

        when:
        McpSchema.CallToolResult result = call(client(), 'current_build_number', [project: 'backend', branch: 'feature/x'])

        then:
        result.isError() != true
        json(textOf(result)) == json(JsonOutput.toJson(BUILD_NUMBER + [branch: 'feature/x']))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == '/api/v1/build-numbers/current/backend/feature%2Fx'
    }

    // TC6
    def "current_build_number turns an API 4xx into a tool error with the API's message"() {
        given:
        stubGet('/api/v1/build-numbers/current/backend/feature%2Fx', 400, [key: 'invalid-request',
                                                                           description: 'Generic description',
                                                                           message: 'The request is not valid: branch'])

        when:
        McpSchema.CallToolResult result = call(client(), 'current_build_number', [project: 'backend', branch: 'feature/x'])

        then:
        result.isError() == true
        textOf(result).contains('The request is not valid: branch')
        !textOf(result).startsWith('Build Bruh API unavailable')
    }

    // TC7
    def "#tool returns the API's JSON unchanged"() {
        given:
        stubGet(path, 200, body)

        when:
        McpSchema.CallToolResult result = call(client(), tool, [:])

        then:
        result.isError() != true
        result.content().size() == 1
        json(textOf(result)) == json(JsonOutput.toJson(body))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == path
        MockApi.requests().first().getHeader('Authorization') == 'Bearer ' + TOKEN

        where:
        tool                    | path                  | body
        'get_stats'             | '/api/v1/stats'       | STATS
        'list_project_branches' | '/api/v1/search-data' | SEARCH_DATA
    }

    // TC8
    def "#tool turns an API 401 into a tool error with the API's message after one request"() {
        given:
        stubGet('/api/v1/builds/42', 401, UNAUTHORIZED)
        stubPost('/api/v1/builds/search', 401, UNAUTHORIZED)
        stubGet('/api/v1/build-numbers/current/backend/main', 401, UNAUTHORIZED)
        stubGet('/api/v1/stats', 401, UNAUTHORIZED)
        stubGet('/api/v1/search-data', 401, UNAUTHORIZED)

        when:
        McpSchema.CallToolResult result = call(client(), tool, arguments)

        then:
        result.isError() == true
        textOf(result).contains('Unknown or revoked token')
        !textOf(result).startsWith('Build Bruh API unavailable')

        and:
        MockApi.requests().size() == 1

        where:
        tool                    | arguments
        'get_build'             | [buildId: 42]
        'search_builds'         | [:]
        'current_build_number'  | [project: 'backend', branch: 'main']
        'get_stats'             | [:]
        'list_project_branches' | [:]
    }

    /** Calls the tool; the server has to offer it first. */
    private static McpSchema.CallToolResult call(McpSyncClient client, String tool, Map arguments) {
        List<String> offered = client.listTools().tools()*.name()
        assert offered.contains(tool), "the server does not offer ${tool}, only ${offered}"
        client.callTool(new McpSchema.CallToolRequest(tool, arguments))
    }

    private static void stubGet(String url, int status, Object body) {
        MockApi.SERVER.stubFor(get(urlEqualTo(url)).willReturn(aResponse()
                .withStatus(status)
                .withHeader('Content-Type', 'application/json')
                .withBody(JsonOutput.toJson(body))))
    }

    private static void stubPost(String url, int status, Object body) {
        MockApi.SERVER.stubFor(post(urlEqualTo(url)).willReturn(aResponse()
                .withStatus(status)
                .withHeader('Content-Type', 'application/json')
                .withBody(JsonOutput.toJson(body))))
    }
}
