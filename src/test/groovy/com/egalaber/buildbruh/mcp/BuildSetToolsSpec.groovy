package com.egalaber.buildbruh.mcp

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse
import static com.github.tomakehurst.wiremock.client.WireMock.get
import static com.github.tomakehurst.wiremock.client.WireMock.post
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo

import com.github.tomakehurst.wiremock.verification.LoggedRequest
import groovy.json.JsonOutput
import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.spec.McpSchema

/** The build set tools over Streamable HTTP with a Team token. */
class BuildSetToolsSpec extends BaseMcpSpec {

    static final List<String> TOOLS = [
            'list_build_sets', 'list_build_set_names', 'get_build_set', 'resolve_build_set', 'preview_build_templates']

    /** A build set template as the API returns it (IBuildSetTemplate). */
    static final Map STAGING = [
            id            : 3,
            name          : 'staging',
            buildTemplates: [
                    [id: 7, project: 'backend', branch: 'main', buildNumber: 42, data: [:]],
                    [id: 8, project: 'frontend', branch: 'main', data: [qa: 'passed']],
            ],
    ]

    /** The Team's build set templates as the API returns them. */
    static final List<Map> BUILD_SETS = [STAGING, [id: 4, name: 'prod', buildTemplates: []]]

    static final List<String> NAMES = ['staging', 'prod']

    /** The builds a build set resolves to as the API returns them (IBuildSet). */
    static final Map RESOLVED = [
            name  : 'staging',
            builds: [
                    backend : [id: 10, projectName: 'backend', branchName: 'main', buildNumber: 42, data: [git: [sha: '3f2c1ab']]],
                    frontend: [id: 11, projectName: 'frontend', branchName: 'main', buildNumber: 7, data: [qa: 'passed']],
            ],
    ]

    /** The ad-hoc templates a client previews: one pinned, one by data. */
    static final List<Map> TEMPLATES = [
            [project: 'backend', branch: 'main', buildNumber: 42],
            [project: 'frontend', branch: 'main', data: [qa: 'passed']],
    ]

    static final Map PREVIEWED = RESOLVED + [name: 'verification-result']

    static final Map UNAUTHORIZED = [key: 'unauthorized', description: 'Generic description', message: 'Unknown or revoked token']

    // TC1
    def "The five build set tools are offered, read-only and with a description"() {
        when:
        List<McpSchema.Tool> offered = client().listTools().tools()

        then:
        TOOLS.every { name ->
            McpSchema.Tool tool = offered.find { it.name() == name }
            tool != null && tool.annotations().readOnlyHint() == true && tool.description() != null && !tool.description().isBlank()
        }
    }

    // TC2
    def "list_build_sets returns the API's build sets unchanged"() {
        given:
        stubGet('/api/v1/build-sets', 200, BUILD_SETS)

        when:
        McpSchema.CallToolResult result = call(client(), 'list_build_sets', [:])

        then:
        result.isError() != true
        result.content().size() == 1
        json(textOf(result)) == json(JsonOutput.toJson(BUILD_SETS))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == '/api/v1/build-sets'
        MockApi.requests().first().getHeader('Authorization') == 'Bearer ' + TOKEN
    }

    // TC2
    def "list_build_set_names returns the API's names unchanged"() {
        given:
        stubGet('/api/v1/build-sets/names', 200, NAMES)

        when:
        McpSchema.CallToolResult result = call(client(), 'list_build_set_names', [:])

        then:
        result.isError() != true
        result.content().size() == 1
        json(textOf(result)) == NAMES

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == '/api/v1/build-sets/names'
        MockApi.requests().first().getHeader('Authorization') == 'Bearer ' + TOKEN
    }

    // TC3
    def "get_build_set returns the API's build set unchanged"() {
        given:
        stubGet('/api/v1/build-sets/staging', 200, STAGING)

        when:
        McpSchema.CallToolResult result = call(client(), 'get_build_set', [name: 'staging'])

        then:
        result.isError() != true
        result.content().size() == 1
        json(textOf(result)) == json(JsonOutput.toJson(STAGING))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == '/api/v1/build-sets/staging'
        MockApi.requests().first().getHeader('Authorization') == 'Bearer ' + TOKEN
    }

    // TC3
    def "resolve_build_set returns the API's resolved builds unchanged"() {
        given:
        stubGet('/api/v1/build-sets/of/staging', 200, RESOLVED)

        when:
        McpSchema.CallToolResult result = call(client(), 'resolve_build_set', [name: 'staging'])

        then:
        result.isError() != true
        result.content().size() == 1
        json(textOf(result)) == json(JsonOutput.toJson(RESOLVED))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == '/api/v1/build-sets/of/staging'
        MockApi.requests().first().getHeader('Authorization') == 'Bearer ' + TOKEN
    }

    // TC3
    def "#tool URL-encodes the build set name in the path"() {
        given:
        stubGet(path, 200, body)

        when:
        McpSchema.CallToolResult result = call(client(), tool, [name: 'team/staging'])

        then:
        result.isError() != true
        json(textOf(result)) == json(JsonOutput.toJson(body))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == path

        where:
        tool                | path                                | body
        'get_build_set'     | '/api/v1/build-sets/team%2Fstaging'    | STAGING + [name: 'team/staging']
        'resolve_build_set' | '/api/v1/build-sets/of/team%2Fstaging' | RESOLVED + [name: 'team/staging']
    }

    // TC4
    def "preview_build_templates posts the templates unchanged to verify, calls nothing else and returns the API's build set"() {
        given:
        stubPost('/api/v1/build-sets/verify', 200, PREVIEWED)

        when:
        McpSchema.CallToolResult result = call(client(), 'preview_build_templates', [templates: TEMPLATES])

        then:
        result.isError() != true
        result.content().size() == 1
        json(textOf(result)) == json(JsonOutput.toJson(PREVIEWED))

        and: 'one request, to verify only: nothing is saved'
        MockApi.requests().size() == 1
        LoggedRequest sent = MockApi.requests().first()
        sent.method.value() == 'POST'
        sent.url == '/api/v1/build-sets/verify'
        sent.getHeader('Authorization') == 'Bearer ' + TOKEN
        json(sent.bodyAsString) == TEMPLATES
    }

    // TC5
    def "#tool turns an API 404 into a tool error with the API's message"() {
        given:
        stubGet(path, 404, [key: 'not-found', description: 'Generic description',
                            message: 'No BuildSetTemplate found for name=staging'])

        when:
        McpSchema.CallToolResult result = call(client(), tool, [name: 'staging'])

        then:
        result.isError() == true
        textOf(result).contains('No BuildSetTemplate found for name=staging')
        !textOf(result).startsWith('Build Bruh API unavailable')

        where:
        tool                | path
        'get_build_set'     | '/api/v1/build-sets/staging'
        'resolve_build_set' | '/api/v1/build-sets/of/staging'
    }

    // TC6
    def "preview_build_templates turns an API 400 into a tool error with the API's message"() {
        given:
        stubPost('/api/v1/build-sets/verify', 400, [key: 'invalid-request', description: 'Generic description',
                                                    message: 'The request is not valid: templates must not be empty'])

        when:
        McpSchema.CallToolResult result = call(client(), 'preview_build_templates', [templates: []])

        then:
        result.isError() == true
        textOf(result).contains('The request is not valid: templates must not be empty')
        !textOf(result).startsWith('Build Bruh API unavailable')
    }

    // TC7
    def "#tool turns an API 401 into a tool error with the API's message after one request"() {
        given:
        stubGet('/api/v1/build-sets', 401, UNAUTHORIZED)
        stubGet('/api/v1/build-sets/names', 401, UNAUTHORIZED)
        stubGet('/api/v1/build-sets/staging', 401, UNAUTHORIZED)
        stubGet('/api/v1/build-sets/of/staging', 401, UNAUTHORIZED)
        stubPost('/api/v1/build-sets/verify', 401, UNAUTHORIZED)

        when:
        McpSchema.CallToolResult result = call(client(), tool, arguments)

        then:
        result.isError() == true
        textOf(result).contains('Unknown or revoked token')
        !textOf(result).startsWith('Build Bruh API unavailable')

        and:
        MockApi.requests().size() == 1

        where:
        tool                       | arguments
        'list_build_sets'          | [:]
        'list_build_set_names'     | [:]
        'get_build_set'            | [name: 'staging']
        'resolve_build_set'        | [name: 'staging']
        'preview_build_templates'  | [templates: TEMPLATES]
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
