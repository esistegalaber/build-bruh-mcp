package com.egalaber.buildbruh.mcp

import io.modelcontextprotocol.spec.McpSchema
import java.nio.charset.StandardCharsets
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClientException
import spock.lang.Specification

/** How an API call's outcome becomes a tool result, without a server. */
class ApiToolResultsSpec extends Specification {

    def "The API's JSON is returned as it is, not as an error"() {
        when:
        McpSchema.CallToolResult result = ApiToolResults.call { '[ {"a" : 1} ]' }

        then:
        result.isError() == false
        text(result) == '[ {"a" : 1} ]'
    }

    def "A 4xx whose body is an IExceptionInfo gives its message"() {
        when:
        McpSchema.CallToolResult result = ApiToolResults.call {
            throw clientError(HttpStatus.NOT_FOUND, '{"key":"not-found","description":"d","message":"No such project"}')
        }

        then:
        result.isError() == true
        text(result) == 'No such project'
    }

    def "A 4xx gives the status line when the IExceptionInfo has no message, or the body is empty or not JSON"() {
        when:
        McpSchema.CallToolResult result = ApiToolResults.call { throw clientError(HttpStatus.BAD_REQUEST, body) }

        then:
        result.isError() == true
        text(result) == '400 Bad Request'

        where:
        body << ['{"key":"invalid-request"}', '{"key":"invalid-request","message":" "}', '', 'oops', '[1]']
    }

    def "A 5xx is unavailable, with the status line"() {
        when:
        McpSchema.CallToolResult result = ApiToolResults.call {
            throw HttpServerErrorException.create(HttpStatus.BAD_GATEWAY, 'Bad Gateway', new HttpHeaders(), new byte[0],
                    StandardCharsets.UTF_8)
        }

        then:
        result.isError() == true
        text(result) == 'Build Bruh API unavailable: 502 Bad Gateway'
    }

    def "A connection failure is unavailable, with its reason"() {
        when:
        McpSchema.CallToolResult result = ApiToolResults.call {
            throw new ResourceAccessException('I/O error', new IOException((String) reason))
        }

        then:
        result.isError() == true
        text(result) == expected

        where:
        reason             | expected
        'Connection reset' | 'Build Bruh API unavailable: Connection reset'
        null               | 'Build Bruh API unavailable: IOException'
    }

    def "Another client failure is unavailable too"() {
        when:
        McpSchema.CallToolResult result = ApiToolResults.call { throw new RestClientException('no converter') }

        then:
        result.isError() == true
        text(result) == 'Build Bruh API unavailable: no converter'
    }

    def "A call without an Authorization header to forward is a tool error"() {
        when:
        McpSchema.CallToolResult result = ApiToolResults.call { throw new MissingAuthorizationException() }

        then:
        result.isError() == true
        text(result).contains('Authorization')
    }

    private static HttpClientErrorException clientError(HttpStatus status, String body) {
        HttpClientErrorException.create(status, status.reasonPhrase, new HttpHeaders(), body.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8)
    }

    private static String text(McpSchema.CallToolResult result) {
        result.content().collect { ((McpSchema.TextContent) it).text() }.join('\n')
    }
}
