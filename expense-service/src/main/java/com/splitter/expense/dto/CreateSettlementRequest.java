package com.splitter.expense.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record CreateSettlementRequest(
        @NotNull Long groupId,
        @NotNull Long fromUser,
        @NotNull Long toUser,
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount) {
}
