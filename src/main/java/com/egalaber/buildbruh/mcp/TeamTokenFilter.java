package com.egalaber.buildbruh.mcp;

import com.egalaber.buildbruh.mcp.api.model.IExceptionInfo;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lets a request through to {@code /mcp} only with a well-formed Team token: {@code Authorization: Bearer bruh_} and 43
 * base64url characters. Whether the token is known is the API's business. Any other request gets a {@code 401}
 * {@link IExceptionInfo} like the API's, without {@code WWW-Authenticate} (MCP clients take it as the start of OAuth
 * discovery, and there is none). Never logs the header.
 */
public class TeamTokenFilter extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(TeamTokenFilter.class);
    private static final Pattern WELL_FORMED = Pattern.compile("^Bearer bruh_[A-Za-z0-9_-]{43}$");

    private final JsonMapper json;

    public TeamTokenFilter(JsonMapper json) {
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && WELL_FORMED.matcher(authorization).matches()) {
            chain.doFilter(request, response);
            return;
        }
        LOG.debug("Unauthorized: {} {} without a well-formed Team token", request.getMethod(), request.getRequestURI());
        IExceptionInfo body = new IExceptionInfo()
                .key(IExceptionInfo.KeyEnum.UNAUTHORIZED)
                .description("Your request was not authorized.")
                .message("Send a Team token as 'Authorization: Bearer bruh_...' (bruh_ and 43 characters).");
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(json.writeValueAsString(body));
    }
}
