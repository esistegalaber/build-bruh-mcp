package com.egalaber.buildbruh.mcp

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.classic.spi.ThrowableProxyUtil
import ch.qos.logback.core.AppenderBase
import java.util.concurrent.CopyOnWriteArrayList
import org.slf4j.LoggerFactory

/** Captures what the server logs while a spec runs (attach in setup, detach in cleanup). */
class CapturedLog extends AppenderBase<ILoggingEvent> {
    /** Loggers of the specs' own side (the stubbed API, the MCP client): not the server's log. */
    private static final List<String> TEST_SIDE = ['wiremock', 'org.wiremock', 'com.github.tomakehurst', 'org.eclipse.jetty',
                                                  'io.modelcontextprotocol.client']

    private final List<ILoggingEvent> events = new CopyOnWriteArrayList<>()

    static CapturedLog attach() {
        CapturedLog log = new CapturedLog()
        log.start()
        ((Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME)).addAppender(log)
        log
    }

    void detach() {
        ((Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME)).detachAppender(this)
        stop()
    }

    @Override
    protected void append(ILoggingEvent event) {
        events.add(event)
    }

    /** Every line the server logged, message and stack trace, one per line of text. */
    List<String> lines() {
        events.findAll { ILoggingEvent e -> !TEST_SIDE.any { e.loggerName.startsWith(it) } }.collect { ILoggingEvent e ->
            e.formattedMessage + (e.throwableProxy ? '\n' + ThrowableProxyUtil.asString(e.throwableProxy) : '')
        }
    }

    String everything() {
        lines().join('\n')
    }
}
