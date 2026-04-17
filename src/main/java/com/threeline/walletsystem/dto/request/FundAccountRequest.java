package com.threeline.walletsystem.dto.request;

import java.math.BigDecimal;

public record FundAccountRequest(
        String accountNumber,
        BigDecimal amount
) {
}
