package com.splitter.group.client;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@RequiredArgsConstructor
public class UserClient {
    private final RestClient userRestClient;

    public boolean exists(Long userId) {
        Boolean exists = userRestClient.get()
                .uri("/api/users/{id}/exists", userId)
                .retrieve()
                .body(Boolean.class);
        return Boolean.TRUE.equals(exists);
    }
}
