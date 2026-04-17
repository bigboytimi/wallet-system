package com.threeline.walletsystem.dto.request;

import java.math.BigDecimal;

public record TransferRequest(
        String fromAccount,
        String toAccount,
        BigDecimal amount
) {
}
