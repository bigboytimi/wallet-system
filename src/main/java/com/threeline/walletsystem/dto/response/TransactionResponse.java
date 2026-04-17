package com.threeline.walletsystem.dto.response;

import com.threeline.walletsystem.model.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        String reference,
        TransactionType type,
        BigDecimal amount,
        BigDecimal balanceBefore,
        BigDecimal balanceAfter,
        String accountNumber,
        String counterpartyAccount,
        String description,
        LocalDateTime createdAt
) {
}