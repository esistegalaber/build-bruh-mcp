package com.egalaber.buildbruh.mcp

import groovy.json.JsonSlurper
import io.modelcontextprotocol.client.McpClient
import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport
import io.modelcontextprotocol.spec.McpSchema
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import spock.lang.Specification

/**
 * The server on a random port, its API stubbed by {@link MockApi}, and what a real MCP client does against it: the
 * MCP Java SDK's client over Streamable HTTP, or plain POSTs where the spec needs the raw response.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class BaseMcpSpec extends Specification {
    /** A well-formed Team token: bruh_ and 43 base64url characters. */
    static final String TOKEN = 'bruh_' + 'AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-aBcDe'

    static final String INITIALIZE = '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18",' +
            '"capabilities":{},"clientInfo":{"name":"spec","version":"1"}}}'

    @LocalServerPort
    Integer port

    HttpClient http = HttpClient.newHttpClient()
    private final List<McpSyncClient> clients = []

    @DynamicPropertySource
    static void apiIsStubbed(DynamicPropertyRegistry registry) {
        MockApi.configure(registry)
    }

    def setup() {
        MockApi.reset()
    }

    def cleanup() {
        clients.each {
            try {
                it.closeGracefully()
            } catch (Exception ignored) {
                // the server is stateless: nothing to close
            }
        }
    }

    protected String mcpUrl() {
        "http://localhost:${port}/mcp"
    }

    /** An MCP client that sends this Authorization header value with every request, initialized. */
    protected McpSyncClient client(String authorization = 'Bearer ' + TOKEN) {
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder("http://localhost:${port}")
                .endpoint('/mcp')
                .requestBuilder(HttpRequest.newBuilder().header('Authorization', authorization))
                .build()
        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(20))
                .initializationTimeout(Duration.ofSeconds(20))
                .build()
        clients << client
        client.initialize()
        client
    }

    /** Calls list_projects; the server has to offer the tool first. */
    protected static McpSchema.CallToolResult listProjects(McpSyncClient client) {
        List<String> offered = client.listTools().tools()*.name()
        assert offered.contains('list_projects'), "the server does not offer list_projects, only ${offered}"
        client.callTool(new McpSchema.CallToolRequest('list_projects', [:]))
    }

    /** The text of the result's content, joined. */
    protected static String textOf(McpSchema.CallToolResult result) {
        result.content().collect { it instanceof McpSchema.TextContent ? it.text() : it.toString() }.join('\n')
    }

    /** POST a JSON-RPC message to /mcp; the Authorization header is left out when null. */
    protected HttpResponse<String> post(String body, String authorization) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(mcpUrl()))
                .header('Content-Type', 'application/json')
                .header('Accept', 'application/json, text/event-stream')
                .POST(HttpRequest.BodyPublishers.ofString(body))
        if (authorization != null) {
            request.header('Authorization', authorization)
        }
        http.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }

    protected static Object json(String text) {
        new JsonSlurper().parseText(text)
    }
}
