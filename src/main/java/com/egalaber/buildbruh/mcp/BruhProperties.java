package com.egalaber.buildbruh.mcp;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The server's configuration.
 *
 * @param apiUrl where the Build Bruh API is (env {@code BRUH_API_URL}); required
 */
@ConfigurationProperties("bruh")
public record BruhProperties(String apiUrl) {

    public BruhProperties {
        if (apiUrl == null || apiUrl.isBlank()) {
            throw new IllegalStateException(
                    "BRUH_API_URL (bruh.api-url) is required: set it to the Build Bruh API's address, e.g. http://localhost:8080");
        }
        try {
            URI uri = URI.create(apiUrl.trim());
            if (uri.getScheme() == null || uri.getHost() == null) {
                throw new IllegalArgumentException("no scheme or host");
            }
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(
                    "BRUH_API_URL (bruh.api-url) is not a valid URL, e.g. http://localhost:8080: " + e.getMessage(), e);
        }
        apiUrl = apiUrl.trim();
    }
}
