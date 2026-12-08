package com.egalaber.buildbruh.mcp

import com.github.tomakehurst.wiremock.verification.LoggedRequest
import io.modelcontextprotocol.spec.McpSchema

/** What list_projects returns when the API does not answer with the projects. */
class ApiErrorsSpec extends BaseMcpSpec {

    // TC5
    def "An API 401 becomes a tool error with the API's message and no data"() {
        given:
        MockApi.failsWith(401, 'unauthorized', 'Unknown or revoked token')

        when:
        McpSchema.CallToolResult result = listProjects(client())

        then:
        result.isError() == true
        textOf(result).contains('Unknown or revoked token')
        !textOf(result).contains('"branches"')
        result.structuredContent() == null
    }

    // TC6
    def "An API #status with an IExceptionInfo body becomes a tool error with its message"() {
        given:
        MockApi.failsWith(status, key, message)

        when:
        McpSchema.CallToolResult result = listProjects(client())

        then:
        result.isError() == true
        textOf(result).contains(message)
        !textOf(result).startsWith('Build Bruh API unavailable')

        where:
        status | key               | message
        404    | 'not-found'       | 'No Project found for projectId=42'
        400    | 'invalid-request' | 'The request is not valid: nothing to list'
    }

    // TC6
    def "An API 4xx with a body that is not JSON becomes a tool error with the status line"() {
        given:
        MockApi.failsWithPlainText(404, 'plain-text-not-json')

        when:
        McpSchema.CallToolResult result = listProjects(client())

        then:
        result.isError() == true
        textOf(result).contains('404')
        textOf(result).contains('Not Found')
        !textOf(result).startsWith('Build Bruh API unavailable')
    }

    // TC7
    def "An API 503 becomes an unavailable tool error and is not retried"() {
        given:
        MockApi.failsWith(503, 'unauthorized', 'Maintenance')

        when:
        McpSchema.CallToolResult result = listProjects(client())

        then:
        result.isError() == true
        textOf(result).startsWith('Build Bruh API unavailable')
        MockApi.requests().size() == 1
    }

    // TC7
    def "A connection the API resets becomes an unavailable tool error and is not retried"() {
        given:
        MockApi.dropsTheConnection()

        when:
        McpSchema.CallToolResult result = listProjects(client())

        then:
        result.isError() == true
        textOf(result).startsWith('Build Bruh API unavailable')
        MockApi.requests().size() == 1
    }
}
