package com.splitter.expense.dto;

import com.splitter.expense.entity.Expense;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ExpenseResponse(Long id, Long groupId, Long paidBy, BigDecimal amount, String description,
                              Instant createdAt, List<Split> splits) {
    public record Split(Long userId, BigDecimal share) {
    }

    public static ExpenseResponse from(Expense e) {
        return new ExpenseResponse(e.getId(), e.getGroupId(), e.getPaidBy(), e.getAmount(), e.getDescription(),
                e.getCreatedAt(), e.getSplits().stream().map(s -> new Split(s.getUserId(), s.getShare())).toList());
    }
}
