package com.bank.business.usecase;

import com.bank.business.contract.GetCreditAccounts;
import com.bank.business.contract.GetCustomerBasicInfo;
import com.bank.business.contract.GetOverduePayments;
import com.bank.business.entities.*;

import java.util.List;
import java.util.Objects;

import static com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse.*;
import static com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse.Reason.KYC_NOT_VERIFIED;
import static com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse.Reason.NO_CREDIT_HISTORY;
import static java.util.Collections.emptyList;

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
        String customerId = request.customerId();

        CustomerBasicInfo basicInfo = getCustomerBasicInfo.invoke(customerId);
        if (basicInfo == null || basicInfo.kycStatus() != KycStatus.VERIFIED) {
            return notEligible(KYC_NOT_VERIFIED);
        }

        List<CreditAccount> accounts = getCreditAccounts.invoke(customerId);
        if (accounts == null || accounts.isEmpty()) {
            return notEligible(NO_CREDIT_HISTORY);
        }

        List<OverduePayment> overduePayments = getOverduePayments.invoke(customerId);
        if (overduePayments == null) {
            overduePayments = emptyList();
        }

        CreditScoreCalculator.Result result = calculator.calculate(accounts, overduePayments);

        Accounts accountsSummary = new Accounts(result.cardCount(), result.loanCount(), result.mortgageCount());
        Bonuses bonuses = new Bonuses(result.accountMixBonus());
        Penalties penalties = new Penalties(result.utilizationPenalty(), result.overduePaymentPenalty(), result.defaultPenalty());

        Summary summary = new Summary(accountsSummary, bonuses, penalties, result.finalScore());
        return eligible(summary);
    }
}
