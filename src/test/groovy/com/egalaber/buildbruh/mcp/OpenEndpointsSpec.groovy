package com.egalaber.buildbruh.mcp

import java.net.http.HttpRequest
import java.net.http.HttpResponse

/** Only /mcp needs a token: the health endpoint stays open. */
class OpenEndpointsSpec extends BaseMcpSpec {

    def "The health endpoint answers without a token, and the API is not called"() {
        when:
        HttpResponse<String> response = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:${port}/actuator/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString())

        then:
        response.statusCode() == 200
        json(response.body()).status == 'UP'
        MockApi.requests().isEmpty()
    }
}
