package com.egalaber.buildbruh.mcp

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import io.modelcontextprotocol.spec.McpSchema
import java.net.http.HttpResponse
import org.slf4j.LoggerFactory

/** The token is a credential: it is in no log line, with the server's own packages (and the frameworks') at DEBUG. */
class TokenNeverLoggedSpec extends BaseMcpSpec {
    static final List<String> LOGGERS = ['com.egalaber.buildbruh.mcp', 'org.springframework.ai', 'org.springframework.web',
                                         'io.modelcontextprotocol']

    CapturedLog log
    Map<String, Level> levels = [:]

    def setup() {
        LOGGERS.each {
            Logger logger = (Logger) LoggerFactory.getLogger(it)
            levels[it] = logger.level
            logger.level = Level.DEBUG
        }
        log = CapturedLog.attach()
    }

    def cleanup() {
        log.detach()
        levels.each { name, level -> ((Logger) LoggerFactory.getLogger(name)).level = level }
    }

    // TC8
    def "The token appears in no log line after a successful call, an API 401 and a malformed header"() {
        given:
        String secret = TOKEN.substring('bruh_'.length())
        MockApi.listsProjects()

        when: 'a successful call'
        McpSchema.CallToolResult ok = listProjects(client())

        and: 'a call the API refuses'
        MockApi.reset()
        MockApi.failsWith(401, 'unauthorized', 'Unknown or revoked token')
        McpSchema.CallToolResult refused = listProjects(client())

        and: 'a header that is the token with one character too many'
        HttpResponse<String> malformed = post(INITIALIZE, 'Bearer ' + TOKEN + 'x')

        then: 'the three runs happened as expected'
        ok.isError() != true
        textOf(ok).contains('backend')
        refused.isError() == true
        malformed.statusCode() == 401

        and: 'something was logged, and not the token'
        !log.lines().isEmpty()
        !log.everything().contains(TOKEN)
        !log.everything().contains(secret)
    }
}
