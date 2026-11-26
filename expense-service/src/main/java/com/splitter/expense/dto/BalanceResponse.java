package com.splitter.expense.dto;

import java.math.BigDecimal;

/** Positive balance = the user is owed money; negative = the user owes money. */
public record BalanceResponse(Long userId, String name, BigDecimal balance) {
}
