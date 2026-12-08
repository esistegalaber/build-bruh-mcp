package com.egalaber.buildbruh.mcp

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse
import static com.github.tomakehurst.wiremock.client.WireMock.post
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo

import io.modelcontextprotocol.spec.McpSchema

/** The remaining arguments of search_deployments reach the API as given, and only those. */
class DeploymentSearchArgumentsSpec extends BaseMcpSpec {

    def "#description is sent as given and nothing else"() {
        given:
        MockApi.SERVER.stubFor(post(urlEqualTo('/api/v1/deployments/search')).willReturn(aResponse()
                .withStatus(200)
                .withHeader('Content-Type', 'application/json')
                .withBody('{"data":[],"page":2,"totalElements":0,"totalPages":0,"hasNext":false}')))

        when:
        McpSchema.CallToolResult result = client().callTool(new McpSchema.CallToolRequest('search_deployments', arguments))

        then:
        result.isError() != true

        and:
        MockApi.requests().size() == 1
        json(MockApi.requests().first().bodyAsString) == arguments

        where:
        description        | arguments
        'page'             | [page: 2]
        'sortAttribute'    | [sortAttribute: 'deployedAt']
        'sortDirection'    | [sortDirection: 'ASC']
        'all the fields'   | [serverName: 'staging-01', data: [tests: [failed: 0]], page: 1, pageSize: 20, sortAttribute: 'deployedAt', sortDirection: 'DESC']
    }
}
