package com.splitter.expense.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class ClientConfig {
    @Bean
    RestClient groupRestClient(RestClient.Builder builder, @Value("${services.group-url}") String url) {
        return builder.baseUrl(url).build();
    }

    @Bean
    RestClient userRestClient(RestClient.Builder builder, @Value("${services.user-url}") String url) {
        return builder.baseUrl(url).build();
    }
}
