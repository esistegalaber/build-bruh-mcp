package com.egalaber.buildbruh.mcp

import io.modelcontextprotocol.spec.McpSchema
import spock.lang.Specification

/** The template filling of setup_pipeline, without a server. */
class PipelinePromptsSpec extends Specification {

    private static String text(String project, String ci) {
        McpSchema.GetPromptResult result = new PipelinePrompts().setupPipeline(project, ci)
        ((McpSchema.TextContent) result.messages().first().content()).text()
    }

    def "blank or missing arguments fall back to the lookup instructions"() {
        when:
        String text = text(project, ci)

        then:
        text.contains(PipelinePrompts.NO_PROJECT)
        text.contains(PipelinePrompts.NO_CI)
        !text.contains('{{')

        where:
        project | ci
        null    | null
        ''      | '   '
    }

    def "given arguments replace the placeholders, stripped"() {
        when:
        String text = text(' backend ', ' Jenkins ')

        then:
        text.contains('**Project:** backend\n')
        text.contains('**CI system:** Jenkins\n')
        !text.contains(PipelinePrompts.NO_PROJECT)
        !text.contains('{{')
    }
}
