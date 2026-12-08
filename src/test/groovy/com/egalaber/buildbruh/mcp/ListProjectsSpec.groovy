package com.egalaber.buildbruh.mcp

import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.spec.McpSchema
import java.net.http.HttpResponse

/** list_projects over Streamable HTTP with a Team token. */
class ListProjectsSpec extends BaseMcpSpec {

    // TC1
    def "list_projects returns the API's projects and calls the API with the client's Authorization header"() {
        given:
        MockApi.listsProjects()

        when:
        McpSyncClient client = client()
        List<McpSchema.Tool> tools = client.listTools().tools()
        McpSchema.CallToolResult result = listProjects(client)

        then:
        McpSchema.Tool tool = tools.find { it.name() == 'list_projects' }
        tool != null
        tool.annotations().readOnlyHint() == true

        and:
        result.isError() != true
        result.content().size() == 1
        json(result.content().first().text()) == json(groovy.json.JsonOutput.toJson(MockApi.PROJECTS))

        and:
        MockApi.requests().size() == 1
        MockApi.projectRequests().size() == 1
        MockApi.projectRequests().first().getHeader('Authorization') == 'Bearer ' + TOKEN
    }

    // TC2
    def "No response of the initialize, tools/list and tools/call exchange carries an Mcp-Session-Id header"() {
        given:
        MockApi.listsProjects()

        when:
        HttpResponse<String> initialize = post(INITIALIZE, 'Bearer ' + TOKEN)
        HttpResponse<String> tools = post('{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}', 'Bearer ' + TOKEN)
        HttpResponse<String> call = post('{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"list_projects",' +
                '"arguments":{}}}', 'Bearer ' + TOKEN)

        then: 'the calls themselves worked'
        initialize.statusCode() == 200
        tools.statusCode() == 200
        tools.body().contains('list_projects')
        call.statusCode() == 200
        call.body().contains('backend')

        and: 'none of them opened a session'
        [initialize, tools, call].every { it.headers().firstValue('Mcp-Session-Id').isEmpty() }
    }
}
