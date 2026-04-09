package com.github.accessreport.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.concurrent.TimeUnit;

@Configuration
public class WebClientConfig {

    @Bean
    public WebClient gitHubWebClient(GitHubProperties props) {
        WebClient.Builder builder = WebClient.builder()
                .baseUrl(props.getApiBaseUrl())
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .exchangeStrategies(ExchangeStrategies.builder()
                        .codecs(c -> c.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                        .build());

        String token = props.getToken();
        if (token != null && !token.isBlank()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }

        return builder.build();
    }

    @Bean
    public CacheManager cacheManager(GitHubProperties props) {
        CaffeineCacheManager manager = new CaffeineCacheManager("accessReport");
	manager.setAsyncCacheMode(true);
        manager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(props.getCacheTtlMinutes(), TimeUnit.MINUTES)
                .maximumSize(100));
        return manager;
    }
}
