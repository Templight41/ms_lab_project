package com.splitter.expense.client;

import com.splitter.expense.dto.UserDto;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class UserClient {
    private final RestClient userRestClient;

    public UserClient(@Qualifier("userRestClient") RestClient userRestClient) {
        this.userRestClient = userRestClient;
    }

    /** Batch-fetches names; returns userId → name. */
    public Map<Long, String> getNames(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        String csv = ids.stream().map(String::valueOf).collect(Collectors.joining(","));
        List<UserDto> users = userRestClient.get()
                .uri(b -> b.path("/api/users").queryParam("ids", csv).build())
                .retrieve()
                .body(new ParameterizedTypeReference<List<UserDto>>() {});
        return users == null ? Map.of() : users.stream().collect(Collectors.toMap(UserDto::id, UserDto::name));
    }
}
