package com.egalaber.buildbruh.mcp

import spock.lang.Specification

class BruhPropertiesSpec extends Specification {

    def "A valid URL is kept, trimmed"() {
        expect:
        new BruhProperties(' http://localhost:8080 ').apiUrl() == 'http://localhost:8080'
    }

    def "A missing or blank URL is refused with a message naming BRUH_API_URL"() {
        when:
        new BruhProperties(url)

        then:
        IllegalStateException e = thrown()
        e.message.contains('BRUH_API_URL')

        where:
        url << [null, '', '   ']
    }

    def "A value that is not an absolute URL is refused with a message naming BRUH_API_URL"() {
        when:
        new BruhProperties(url)

        then:
        IllegalStateException e = thrown()
        e.message.contains('BRUH_API_URL')

        where:
        url << ['localhost:8080/x y', 'not a url', '/just/a/path']
    }
}
