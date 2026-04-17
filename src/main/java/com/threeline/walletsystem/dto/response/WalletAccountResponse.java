package com.threeline.walletsystem.dto.response;

import java.math.BigDecimal;

public record WalletAccountResponse(
        Long userId,
        String name,
        String email,
        String accountNumber,
        BigDecimal balance
) {
}
