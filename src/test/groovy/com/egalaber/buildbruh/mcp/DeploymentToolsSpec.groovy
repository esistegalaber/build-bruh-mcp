package com.egalaber.buildbruh.mcp

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl
import static com.github.tomakehurst.wiremock.client.WireMock.get
import static com.github.tomakehurst.wiremock.client.WireMock.post
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo

import com.github.tomakehurst.wiremock.verification.LoggedRequest
import groovy.json.JsonOutput
import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.spec.McpSchema

/** current_deployment, search_deployments and list_servers over Streamable HTTP with a Team token. */
class DeploymentToolsSpec extends BaseMcpSpec {

    static final List<String> TOOLS = ['current_deployment', 'search_deployments', 'list_servers']

    /** A deployment as the API returns it (IDeployment): builds and data. */
    static final Map DEPLOYMENT = [
            id          : 5,
            serverName  : 'staging-01',
            deployedAt  : '2026-12-01T10:15:30Z',
            builds      : [[id: 10, projectName: 'backend', branchName: 'main', buildNumber: 42, data: [git: [sha: '3f2c1ab']]]],
            data        : ['triggered-by': 'release-pipeline', tests: [passed: 120, failed: 0]],
    ]

    /** A page of deployments as the API returns it (IDeploymentSearchResult). */
    static final Map PAGE = [
            data         : [DEPLOYMENT],
            page         : 0,
            totalElements: 57,
            totalPages   : 12,
            hasNext      : true,
    ]

    /** The Team's servers as the API returns them (IServer). */
    static final List<Map> SERVERS = [
            [id: 1, name: 'staging-01', nickName: 'Staging (EU)', description: 'Shared staging environment'],
            [id: 2, name: 'prod-01'],
    ]

    // TC1
    def "The three tools are offered, read-only and with a description"() {
        when:
        List<McpSchema.Tool> offered = client().listTools().tools()

        then:
        TOOLS.every { name ->
            McpSchema.Tool tool = offered.find { it.name() == name }
            tool != null && tool.annotations().readOnlyHint() == true && tool.description() != null && !tool.description().isBlank()
        }
    }

    // TC2
    def "current_deployment returns the API's deployment unchanged and calls the API with the client's Authorization header"() {
        given:
        stubGet('/api/v1/deployments/staging-01', 200, DEPLOYMENT)

        when:
        McpSchema.CallToolResult result = call(client(), 'current_deployment', [serverName: 'staging-01'])

        then:
        result.isError() != true
        result.content().size() == 1
        json(textOf(result)) == json(JsonOutput.toJson(DEPLOYMENT))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == '/api/v1/deployments/staging-01'
        MockApi.requests().first().getHeader('Authorization') == 'Bearer ' + TOKEN
    }

    // TC2
    def "current_deployment URL-encodes the server name in the path"() {
        given:
        stubGet('/api/v1/deployments/eu%2Fstaging', 200, DEPLOYMENT + [serverName: 'eu/staging'])

        when:
        McpSchema.CallToolResult result = call(client(), 'current_deployment', [serverName: 'eu/staging'])

        then:
        result.isError() != true
        json(textOf(result)) == json(JsonOutput.toJson(DEPLOYMENT + [serverName: 'eu/staging']))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == '/api/v1/deployments/eu%2Fstaging'
    }

    // TC3
    def "current_deployment turns an API 404 into a tool error with the API's message"() {
        given:
        stubGet('/api/v1/deployments/staging-01', 404, [key: 'not-found', description: 'Generic description',
                                                        message: 'No Deployment found for serverName=staging-01'])

        when:
        McpSchema.CallToolResult result = call(client(), 'current_deployment', [serverName: 'staging-01'])

        then:
        result.isError() == true
        textOf(result).contains('No Deployment found for serverName=staging-01')
        !textOf(result).startsWith('Build Bruh API unavailable')
    }

    // TC4
    def "search_deployments sends exactly the given arguments and returns the API's page unchanged"() {
        given:
        stubPost('/api/v1/deployments/search', 200, PAGE)

        when:
        McpSchema.CallToolResult result = call(client(), 'search_deployments',
                [serverName: 'staging-01', data: ['triggered-by': 'release-pipeline'], pageSize: 5])

        then:
        result.isError() != true
        json(textOf(result)) == json(JsonOutput.toJson(PAGE))

        and:
        MockApi.requests().size() == 1
        LoggedRequest sent = MockApi.requests().first()
        sent.method.value() == 'POST'
        sent.url == '/api/v1/deployments/search'
        sent.getHeader('Authorization') == 'Bearer ' + TOKEN
        json(sent.bodyAsString) == [serverName: 'staging-01', data: ['triggered-by': 'release-pipeline'], pageSize: 5]
    }

    // TC4
    def "search_deployments called with no arguments sends an empty JSON object"() {
        given:
        stubPost('/api/v1/deployments/search', 200, PAGE)

        when:
        McpSchema.CallToolResult result = call(client(), 'search_deployments', [:])

        then:
        result.isError() != true
        json(textOf(result)) == json(JsonOutput.toJson(PAGE))

        and:
        MockApi.requests().size() == 1
        json(MockApi.requests().first().bodyAsString) == [:]
    }

    // TC5
    def "list_servers returns the API's servers unchanged"() {
        given:
        stubGet('/api/v1/servers', 200, SERVERS)

        when:
        McpSchema.CallToolResult result = call(client(), 'list_servers', [:])

        then:
        result.isError() != true
        result.content().size() == 1
        json(textOf(result)) == json(JsonOutput.toJson(SERVERS))

        and:
        MockApi.requests().size() == 1
        MockApi.requests().first().url == '/api/v1/servers'
        MockApi.requests().first().getHeader('Authorization') == 'Bearer ' + TOKEN
    }

    // TC6
    def "#tool turns an API 401 into a tool error with the API's message after one request"() {
        given:
        stubGet('/api/v1/deployments/staging-01', 401, UNAUTHORIZED)
        stubPost('/api/v1/deployments/search', 401, UNAUTHORIZED)
        stubGet('/api/v1/servers', 401, UNAUTHORIZED)

        when:
        McpSchema.CallToolResult result = call(client(), tool, arguments)

        then:
        result.isError() == true
        textOf(result).contains('Unknown or revoked token')
        !textOf(result).startsWith('Build Bruh API unavailable')

        and:
        MockApi.requests().size() == 1

        where:
        tool                  | arguments
        'current_deployment'  | [serverName: 'staging-01']
        'search_deployments'  | [:]
        'list_servers'        | [:]
    }

    static final Map UNAUTHORIZED = [key: 'unauthorized', description: 'Generic description', message: 'Unknown or revoked token']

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
