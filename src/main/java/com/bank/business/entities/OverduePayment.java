package com.bank.business.entities;

import java.time.LocalDate;

public record OverduePayment(
        int daysLate,
        LocalDate occurredAt
) {
}
