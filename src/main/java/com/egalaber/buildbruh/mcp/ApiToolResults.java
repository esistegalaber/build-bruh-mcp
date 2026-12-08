package com.egalaber.buildbruh.mcp;

import com.egalaber.buildbruh.mcp.api.model.IExceptionInfo;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.function.Supplier;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Turns an API call into a tool result: the API's JSON as it is, or a tool error ({@code isError}) a model can tell from
 * data. A {@code 4xx} gives the API's message (the status line when the body isn't an {@code IExceptionInfo}); a
 * {@code 5xx}, a timeout or a connection failure gives {@code Build Bruh API unavailable: <reason>}. Nothing is retried.
 * Every tool wraps its API call in {@link #call}.
 */
public final class ApiToolResults {

    static final String UNAVAILABLE = "Build Bruh API unavailable: ";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private ApiToolResults() {}

    /** Runs the call, which returns the API's JSON, and wraps its outcome. */
    public static McpSchema.CallToolResult call(Supplier<String> apiCall) {
        try {
            return text(apiCall.get(), false);
        } catch (MissingAuthorizationException e) {
            return text(e.getMessage(), true);
        } catch (RestClientResponseException e) {
            return text(e.getStatusCode().is4xxClientError() ? clientError(e) : UNAVAILABLE + statusLine(e), true);
        } catch (RestClientException e) {
            return text(UNAVAILABLE + reason(e), true);
        }
    }

    private static McpSchema.CallToolResult text(String text, boolean isError) {
        return McpSchema.CallToolResult.builder()
                .addTextContent(text)
                .isError(isError)
                .build();
    }

    private static String clientError(RestClientResponseException e) {
        try {
            IExceptionInfo info = JSON.readValue(e.getResponseBodyAsString(), IExceptionInfo.class);
            if (info.getMessage() != null && !info.getMessage().isBlank()) {
                return info.getMessage();
            }
        } catch (RuntimeException notAnExceptionInfo) {
            // the body isn't JSON of the API's error shape: the status line is all there is
        }
        return statusLine(e);
    }

    private static String statusLine(RestClientResponseException e) {
        return (e.getStatusCode().value() + " " + e.getStatusText()).trim();
    }

    private static String reason(RestClientException e) {
        Throwable cause = e.getMostSpecificCause();
        String message = cause.getMessage();
        return message == null || message.isBlank() ? cause.getClass().getSimpleName() : message;
    }
}
