package com.splitter.expense.dto;

import com.splitter.expense.entity.Settlement;

import java.math.BigDecimal;
import java.time.Instant;

public record SettlementResponse(Long id, Long groupId, Long fromUser, Long toUser, BigDecimal amount,
                                 Instant createdAt) {
    public static SettlementResponse from(Settlement s) {
        return new SettlementResponse(s.getId(), s.getGroupId(), s.getFromUser(), s.getToUser(), s.getAmount(),
                s.getCreatedAt());
    }
}
