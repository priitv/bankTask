package com.bank.business.usecase;

import com.bank.business.contract.GetCreditAccounts;
import com.bank.business.contract.GetCustomerBasicInfo;
import com.bank.business.contract.GetOverduePayments;
import com.bank.business.entities.ShowCustomerCreditScoreSummaryRequest;
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse;

import java.util.Objects;

/**
 * Main business-layer use case: ShowCustomerCreditScoreSummary.
 * Fetches data via repository contracts, applies eligibility rules,
 * delegates scoring to calculator, and maps to response DTO.
 */
public final class ShowCustomerCreditScoreSummaryUseCase {

    private final GetCustomerBasicInfo getCustomerBasicInfo;
    private final GetCreditAccounts getCreditAccounts;
    private final GetOverduePayments getOverduePayments;
    private final CreditScoreCalculator calculator;

    public ShowCustomerCreditScoreSummaryUseCase(GetCustomerBasicInfo getCustomerBasicInfo,
                                                 GetCreditAccounts getCreditAccounts,
                                                 GetOverduePayments getOverduePayments) {
        this.getCustomerBasicInfo = Objects.requireNonNull(getCustomerBasicInfo);
        this.getCreditAccounts = Objects.requireNonNull(getCreditAccounts);
        this.getOverduePayments = Objects.requireNonNull(getOverduePayments);
        this.calculator = new CreditScoreCalculator();
    }

    public ShowCustomerCreditScoreSummaryResponse invoke(ShowCustomerCreditScoreSummaryRequest request) {
        return null;
        // return ShowCustomerCreditScoreSummaryResponse.eligible(summary);
    }
}
