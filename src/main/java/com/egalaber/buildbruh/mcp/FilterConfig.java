package com.egalaber.buildbruh.mcp;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/** The token filter guards {@code /mcp} only; everything else (health) stays open. */
@Configuration
public class FilterConfig {

    @Bean
    FilterRegistrationBean<TeamTokenFilter> teamTokenFilter(JsonMapper json) {
        FilterRegistrationBean<TeamTokenFilter> registration = new FilterRegistrationBean<>(new TeamTokenFilter(json));
        registration.addUrlPatterns("/mcp");
        return registration;
    }
}
