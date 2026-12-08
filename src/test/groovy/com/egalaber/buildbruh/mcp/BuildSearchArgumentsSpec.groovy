package com.egalaber.buildbruh.mcp

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse
import static com.github.tomakehurst.wiremock.client.WireMock.post
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo

import io.modelcontextprotocol.spec.McpSchema

/** The remaining arguments of search_builds reach the API as given, and only those. */
class BuildSearchArgumentsSpec extends BaseMcpSpec {

    def "#description is sent as given and nothing else"() {
        given:
        MockApi.SERVER.stubFor(post(urlEqualTo('/api/v1/builds/search')).willReturn(aResponse()
                .withStatus(200)
                .withHeader('Content-Type', 'application/json')
                .withBody('{"data":[],"page":2,"totalElements":0,"totalPages":0,"hasNext":false}')))

        when:
        McpSchema.CallToolResult result = client().callTool(new McpSchema.CallToolRequest('search_builds', arguments))

        then:
        result.isError() != true

        and:
        MockApi.requests().size() == 1
        json(MockApi.requests().first().bodyAsString) == arguments

        where:
        description      | arguments
        'maxBuildNumber' | [maxBuildNumber: 20]
        'page'           | [page: 2]
        'sortAttribute'  | [sortAttribute: 'buildNumber']
        'sortDirection'  | [sortDirection: 'ASC']
        'all the fields' | [project: 'backend', branch: 'main', minBuildNumber: 10, maxBuildNumber: 20, data: [git: [sha: 'abc']], page: 1, pageSize: 20, sortAttribute: 'buildNumber', sortDirection: 'DESC']
    }
}
