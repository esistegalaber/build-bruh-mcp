package com.egalaber.buildbruh.mcp

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl
import static com.github.tomakehurst.wiremock.client.WireMock.get
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.http.Fault
import com.github.tomakehurst.wiremock.verification.LoggedRequest
import groovy.json.JsonOutput
import org.springframework.test.context.DynamicPropertyRegistry

/**
 * The Build Bruh API as the specs' stub: an in-JVM WireMock, one for the whole test JVM so that every Spring context
 * gets the same address. Stubbed per test; {@link #reset()} clears it.
 */
class MockApi {
    static final String PROJECTS_PATH = '/api/v1/projects'

    /** Two projects as the API lists them (IProject), one inactive. */
    static final List<Map> PROJECTS = [
            [id: 1, name: 'backend', active: true, branches: [[id: 10, name: 'main', active: true, projectId: 1]]],
            [id: 2, name: 'frontend', active: false, branches: []],
    ]

    static final WireMockServer SERVER = start()

    private static WireMockServer start() {
        WireMockServer server = new WireMockServer(options().dynamicPort())
        server.start()
        Runtime.runtime.addShutdownHook(new Thread({ server.stop() }))
        server
    }

    static String url() {
        "http://localhost:${SERVER.port()}"
    }

    /** Points the server at the stub, as an operator sets BRUH_API_URL. */
    static void configure(DynamicPropertyRegistry registry) {
        registry.add('bruh.api-url') { url() }
    }

    static void reset() {
        SERVER.resetAll()
    }

    /** The API answering GET /api/v1/projects with these projects. */
    static void listsProjects(List<Map> projects = PROJECTS) {
        SERVER.stubFor(get(urlPathEqualTo(PROJECTS_PATH)).willReturn(aResponse()
                .withHeader('Content-Type', 'application/json')
                .withBody(JsonOutput.toJson(projects))))
    }

    /** The API answering GET /api/v1/projects with this status and an IExceptionInfo body. */
    static void failsWith(int status, String key, String message) {
        SERVER.stubFor(get(urlPathEqualTo(PROJECTS_PATH)).willReturn(aResponse()
                .withStatus(status)
                .withHeader('Content-Type', 'application/json')
                .withBody(JsonOutput.toJson([key: key, description: 'Generic description', message: message]))))
    }

    /** The API answering GET /api/v1/projects with this status and a body that is not JSON. */
    static void failsWithPlainText(int status, String body) {
        SERVER.stubFor(get(urlPathEqualTo(PROJECTS_PATH)).willReturn(aResponse()
                .withStatus(status)
                .withHeader('Content-Type', 'text/plain')
                .withBody(body)))
    }

    /** The API resetting the connection while answering GET /api/v1/projects. */
    static void dropsTheConnection() {
        SERVER.stubFor(get(urlPathEqualTo(PROJECTS_PATH)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)))
    }

    /** Every request the API got so far, whatever its address. */
    static List<LoggedRequest> requests() {
        SERVER.findAll(anyRequestedFor(anyUrl()))
    }

    /** The GET /api/v1/projects requests the API got so far. */
    static List<LoggedRequest> projectRequests() {
        SERVER.findAll(getRequestedFor(urlPathEqualTo(PROJECTS_PATH)))
    }
}
