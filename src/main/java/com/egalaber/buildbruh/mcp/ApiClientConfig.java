package com.egalaber.buildbruh.mcp;

import com.egalaber.buildbruh.mcp.api.BuildNumbersApi;
import com.egalaber.buildbruh.mcp.api.BuildSetsApi;
import com.egalaber.buildbruh.mcp.api.BuildsApi;
import com.egalaber.buildbruh.mcp.api.DeploymentsApi;
import com.egalaber.buildbruh.mcp.api.ProjectsApi;
import com.egalaber.buildbruh.mcp.api.SearchDataApi;
import com.egalaber.buildbruh.mcp.api.ServersApi;
import com.egalaber.buildbruh.mcp.api.StatsApi;
import com.egalaber.buildbruh.mcp.api.invoker.ApiClient;
import java.time.Duration;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.util.Timeout;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** The client of the Build Bruh API: generated from the contract, forwarding the caller's Authorization header. */
@Configuration
@EnableConfigurationProperties(BruhProperties.class)
public class ApiClientConfig {

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    static final Duration READ_TIMEOUT = Duration.ofSeconds(30);

    @Bean
    ApiClient apiClient(BruhProperties properties) {
        // Nothing is retried: a failed call is the tool's error, not a second request
        PoolingHttpClientConnectionManager connections = PoolingHttpClientConnectionManagerBuilder.create()
                .setDefaultConnectionConfig(ConnectionConfig.custom()
                        .setConnectTimeout(Timeout.of(CONNECT_TIMEOUT))
                        .build())
                .build();
        CloseableHttpClient http = HttpClients.custom()
                .setConnectionManager(connections)
                .disableAutomaticRetries()
                .build();
        HttpComponentsClientHttpRequestFactory requestFactory = new HttpComponentsClientHttpRequestFactory(http);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        RestClient restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .requestInterceptor(new ForwardAuthorizationInterceptor())
                .build();
        return new ApiClient(restClient).setBasePath(properties.apiUrl());
    }

    @Bean
    ProjectsApi projectsApi(ApiClient apiClient) {
        return new ProjectsApi(apiClient);
    }

    @Bean
    DeploymentsApi deploymentsApi(ApiClient apiClient) {
        return new DeploymentsApi(apiClient);
    }

    @Bean
    ServersApi serversApi(ApiClient apiClient) {
        return new ServersApi(apiClient);
    }

    @Bean
    BuildSetsApi buildSetsApi(ApiClient apiClient) {
        return new BuildSetsApi(apiClient);
    }

    @Bean
    BuildsApi buildsApi(ApiClient apiClient) {
        return new BuildsApi(apiClient);
    }

    @Bean
    BuildNumbersApi buildNumbersApi(ApiClient apiClient) {
        return new BuildNumbersApi(apiClient);
    }

    @Bean
    StatsApi statsApi(ApiClient apiClient) {
        return new StatsApi(apiClient);
    }

    @Bean
    SearchDataApi searchDataApi(ApiClient apiClient) {
        return new SearchDataApi(apiClient);
    }
}
