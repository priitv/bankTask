package com.bank.business.entities;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreditAccount(
        AccountType type,
        LocalDate openedAt,
        Money currentBalance,
        Money creditLimit,
        AccountStatus status
) {
    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    public boolean isDefaulted() {
        return status == AccountStatus.DEFAULT;
    }

    public boolean canComputeUtilization() {
        return creditLimit != null && creditLimit.amount().compareTo(BigDecimal.ZERO) > 0;
    }
}
