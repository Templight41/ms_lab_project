package com.splitter.expense.client;

import com.splitter.expense.exception.NotFoundException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
public class GroupClient {
    private final RestClient groupRestClient;

    public GroupClient(@Qualifier("groupRestClient") RestClient groupRestClient) {
        this.groupRestClient = groupRestClient;
    }

    public List<Long> getMemberIds(Long groupId) {
        return groupRestClient.get()
                .uri("/api/groups/{id}/members", groupId)
                .retrieve()
                .onStatus(s -> s.value() == HttpStatus.NOT_FOUND.value(), (req, res) -> {
                    throw new NotFoundException("Group not found: " + groupId);
                })
                .body(new ParameterizedTypeReference<List<Long>>() {});
    }
}
