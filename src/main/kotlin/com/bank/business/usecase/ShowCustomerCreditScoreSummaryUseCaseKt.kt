package com.bank.business.usecase

import com.bank.business.contract.GetCreditAccounts
import com.bank.business.contract.GetCustomerBasicInfo
import com.bank.business.contract.GetOverduePayments
import com.bank.business.entities.OverduePayment
import com.bank.business.entities.KycStatus
import com.bank.business.entities.ShowCustomerCreditScoreSummaryRequest
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse.Accounts
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse.Bonuses
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse.Penalties
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse.Reason.KYC_NOT_VERIFIED
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse.Reason.NO_CREDIT_HISTORY
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse.Summary
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse.eligible
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse.notEligible

/**
 * Main business-layer use case: ShowCustomerCreditScoreSummary.
 * Fetches data via repository contracts, applies eligibility rules,
 * delegates scoring to calculator, and maps to response DTO.
 */
class ShowCustomerCreditScoreSummaryUseCaseKt(
    private val getCustomerBasicInfo: GetCustomerBasicInfo,
    private val getCreditAccounts: GetCreditAccounts,
    private val getOverduePayments: GetOverduePayments,
) {
    private val calculator = CreditScoreCalculator()

    fun invoke(request: ShowCustomerCreditScoreSummaryRequest): ShowCustomerCreditScoreSummaryResponse {
        val customerId = request.customerId()

        val basicInfo = getCustomerBasicInfo(customerId)
        if (basicInfo == null || basicInfo.kycStatus() != KycStatus.VERIFIED) {
            return notEligible(KYC_NOT_VERIFIED)
        }

        val accounts = getCreditAccounts(customerId)
        if (accounts == null || accounts.isEmpty()) {
            return notEligible(NO_CREDIT_HISTORY)
        }

        val overduePayments = getOverduePayments(customerId)
            ?: mutableListOf<OverduePayment?>()

        val result = calculator.calculate(accounts, overduePayments)

        val accountsSummary = Accounts(result.cardCount, result.loanCount, result.mortgageCount)
        val bonuses = Bonuses(result.accountMixBonus)
        val penalties = Penalties(result.utilizationPenalty, result.overduePaymentPenalty, result.defaultPenalty)

        val summary = Summary(
            accountsSummary,
            bonuses,
            penalties,
            result.finalScore
        )
        return eligible(summary)
    }
}
