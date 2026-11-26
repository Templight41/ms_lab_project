package com.splitter.expense.dto;

import java.math.BigDecimal;

public record TransferResponse(Long from, String fromName, Long to, String toName, BigDecimal amount) {
}
