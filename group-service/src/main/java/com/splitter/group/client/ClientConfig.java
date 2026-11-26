package com.splitter.group.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class ClientConfig {
    @Bean
    RestClient userRestClient(@Value("${services.user-url}") String url) {
        return RestClient.builder().baseUrl(url).build();
    }
}
