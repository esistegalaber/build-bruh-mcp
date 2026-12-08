package com.egalaber.buildbruh.mcp

import org.springframework.boot.WebApplicationType
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.context.event.ApplicationPreparedEvent
import org.springframework.context.ApplicationEvent
import org.springframework.context.ApplicationListener
import org.springframework.context.ConfigurableApplicationContext
import spock.lang.Specification

/** BRUH_API_URL is required. */
class ApiUrlRequiredSpec extends Specification {

    // TC9
    def "The server does not start without bruh.api-url and the failure names BRUH_API_URL"() {
        given: 'what is logged once logging is set up, where the failure report goes'
        CapturedLog log = null
        ApplicationListener<ApplicationEvent> capture = { ApplicationEvent event ->
            if (event instanceof ApplicationPreparedEvent) {
                log = CapturedLog.attach()
            }
        } as ApplicationListener<ApplicationEvent>

        when:
        Throwable failure = null
        ConfigurableApplicationContext context = null
        try {
            context = new SpringApplicationBuilder(BuildBruhMcpApplication)
                    .web(WebApplicationType.SERVLET)
                    .listeners(capture)
                    .run('--server.port=0')
        } catch (Throwable t) {
            failure = t
        } finally {
            context?.close()
        }
        String reported = (failure ? messagesOf(failure) : '') + '\n' + (log ? log.everything() : '')
        log?.detach()

        then:
        failure != null
        reported.contains('BRUH_API_URL')
    }

    private static String messagesOf(Throwable failure) {
        List<String> messages = []
        for (Throwable t = failure; t != null; t = t.cause) {
            messages << t.message
            t.suppressed.each { messages << it.message }
        }
        messages.join('\n')
    }
}
