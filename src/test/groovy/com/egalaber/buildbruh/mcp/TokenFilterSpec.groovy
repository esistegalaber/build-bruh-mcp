package com.egalaber.buildbruh.mcp

import java.net.http.HttpResponse

/** POST /mcp without a well-formed Team token. */
class TokenFilterSpec extends BaseMcpSpec {

    // TC3
    def "A request without Authorization gets 401 with an unauthorized body, and the API is never called"() {
        given:
        MockApi.listsProjects()

        when:
        HttpResponse<String> response = post(INITIALIZE, null)

        then:
        response.statusCode() == 401
        response.headers().firstValue('Content-Type').orElse('').startsWith('application/json')
        json(response.body()).key == 'unauthorized'
        response.headers().firstValue('WWW-Authenticate').isEmpty()
        MockApi.requests().isEmpty()
    }

    // TC4
    def "A malformed Authorization header (#header) is answered like no header at all"() {
        given:
        MockApi.listsProjects()

        when:
        HttpResponse<String> response = post(INITIALIZE, header)

        then:
        response.statusCode() == 401
        response.headers().firstValue('Content-Type').orElse('').startsWith('application/json')
        json(response.body()).key == 'unauthorized'
        response.headers().firstValue('WWW-Authenticate').isEmpty()
        MockApi.requests().isEmpty()

        where:
        header << [
                'Basic x',
                'Bearer abc',
                'Bearer bruh_' + 'a' * 42,
                'Bearer bruh_' + 'a' * 44,
                'Bearer bruh_' + 'a' * 42 + '+',
        ]
    }
}
