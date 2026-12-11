package com.egalaber.buildbruh.mcp

import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.spec.McpSchema
import java.net.http.HttpResponse

/** The setup_pipeline prompt over Streamable HTTP with a Team token. */
class SetupPipelinePromptSpec extends BaseMcpSpec {

    /** The server has to offer the prompt first; its name and arguments as the client sees them. */
    private static McpSchema.Prompt offeredPrompt(McpSyncClient client) {
        List<McpSchema.Prompt> offered = client.listPrompts().prompts()
        McpSchema.Prompt prompt = offered.find { it.name() == 'setup_pipeline' }
        assert prompt != null, "the server does not offer setup_pipeline, only ${offered*.name()}"
        prompt
    }

    /** The text of the prompt's one message; the prompt has to be offered first. */
    private static String promptText(McpSyncClient client, Map<String, Object> arguments = [:]) {
        offeredPrompt(client)
        McpSchema.GetPromptResult result = client.getPrompt(new McpSchema.GetPromptRequest('setup_pipeline', arguments))
        assert result.messages().size() == 1
        assert result.messages().first().role() == McpSchema.Role.USER
        assert result.messages().first().content() instanceof McpSchema.TextContent
        ((McpSchema.TextContent) result.messages().first().content()).text()
    }

    // TC1
    def "prompts/list offers setup_pipeline with the optional arguments project and ci"() {
        when:
        McpSchema.Prompt prompt = offeredPrompt(client())

        then:
        prompt.arguments()*.name().toSet() == ['project', 'ci'].toSet()
        prompt.arguments().every { it.required() != true }
    }

    // TC2
    def "prompts/get with project and ci names both in the message"() {
        when:
        String text = promptText(client(), [project: 'backend', ci: 'GitLab CI'])

        then:
        text.contains('backend')
        text.contains('GitLab CI')
    }

    // TC3
    def "prompts/get without arguments tells the assistant to use list_projects and to ask for the CI system"() {
        when:
        String text = promptText(client())

        then:
        text.contains('list_projects')
        text =~ /(?i)\bask\b/
        text.contains('CI')
    }

    // TC4
    def "prompts/get covers install, config, registering builds, merging data, deployments and exit codes"() {
        when:
        String text = promptText(client())

        then: 'config: the token is a CI secret'
        text.contains('BRUH_URL')
        text.contains('BRUH_TOKEN')
        text =~ /(?i)secret/

        and: 'the commands of a pipeline'
        text.contains('bruh build register')
        text.contains('bruh build merge-data')
        text.contains('bruh build-set resolve')
        text.contains('bruh deployment record')
        text.contains('bruh deployment merge-data')

        and: 'exit code 3 is worth a retry'
        text =~ /(?i)retry/
        text =~ /\b3\b/

        and: 'the build number is optional'
        text.contains('bruh build-number next')
        text =~ /(?i)optional/
    }

    // TC5
    def "prompts/get calls no API"() {
        given:
        MockApi.listsProjects()

        when:
        String text = promptText(client(), [project: 'backend', ci: 'GitLab CI'])

        then:
        !text.isEmpty()
        MockApi.requests().isEmpty()
    }

    // TC6 (guard)
    def "A prompts/list request without Authorization gets 401, and the API is never called"() {
        given:
        MockApi.listsProjects()

        when:
        HttpResponse<String> response = post('{"jsonrpc":"2.0","id":2,"method":"prompts/list","params":{}}', null)

        then:
        response.statusCode() == 401
        json(response.body()).key == 'unauthorized'
        MockApi.requests().isEmpty()
    }
}
