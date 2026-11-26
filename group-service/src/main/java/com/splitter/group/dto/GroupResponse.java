package com.splitter.group.dto;

import java.time.Instant;
import java.util.List;

public record GroupResponse(Long id, String name, Long createdBy, Instant createdAt, List<Long> memberIds) {
}
