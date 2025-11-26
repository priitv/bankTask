package com.bank.business.entities;

import java.time.LocalDate;

public record CustomerBasicInfo(
        String name,
        LocalDate dateOfBirth,
        KycStatus kycStatus
) {
}
