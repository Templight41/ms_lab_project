package com.splitter.expense.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public record CreateExpenseRequest(
        @NotNull Long groupId,
        @NotNull Long paidBy,
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @Size(max = 255) String description,
        @NotEmpty List<@NotNull Long> participants) {
}
