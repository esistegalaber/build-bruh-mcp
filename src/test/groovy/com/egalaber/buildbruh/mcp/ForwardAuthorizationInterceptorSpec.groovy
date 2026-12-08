package com.egalaber.buildbruh.mcp

import org.springframework.http.HttpMethod
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpResponse
import org.springframework.http.client.support.HttpRequestWrapper
import org.springframework.mock.http.client.MockClientHttpRequest
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import spock.lang.Specification

class ForwardAuthorizationInterceptorSpec extends Specification {
    ForwardAuthorizationInterceptor interceptor = new ForwardAuthorizationInterceptor()
    ClientHttpRequestExecution execution = Mock()
    MockClientHttpRequest outgoing = new MockClientHttpRequest(HttpMethod.GET, URI.create('http://api.example/api/v1/projects'))

    def cleanup() {
        RequestContextHolder.resetRequestAttributes()
    }

    def "The current request's Authorization header is set on the API call, replacing any other"() {
        given:
        MockHttpServletRequest current = new MockHttpServletRequest()
        current.addHeader('Authorization', 'Bearer abc')
        RequestContextHolder.requestAttributes = new ServletRequestAttributes(current)
        outgoing.headers.set('Authorization', 'Bearer other')
        ClientHttpResponse response = Mock()

        when:
        ClientHttpResponse result = interceptor.intercept(outgoing, new byte[0], execution)

        then:
        1 * execution.execute(outgoing, _) >> response
        result.is(response)
        outgoing.headers.getFirst('Authorization') == 'Bearer abc'
    }

    def "Without a current request the call fails and nothing is sent"() {
        when:
        interceptor.intercept(outgoing, new byte[0], execution)

        then:
        thrown(MissingAuthorizationException)
        0 * execution._
    }

    def "Without an Authorization header on the current request the call fails and nothing is sent"() {
        given:
        RequestContextHolder.requestAttributes = new ServletRequestAttributes(new MockHttpServletRequest())

        when:
        interceptor.intercept(outgoing, new byte[0], execution)

        then:
        thrown(MissingAuthorizationException)
        0 * execution._
        !outgoing.headers.containsHeader('Authorization')
    }
}
