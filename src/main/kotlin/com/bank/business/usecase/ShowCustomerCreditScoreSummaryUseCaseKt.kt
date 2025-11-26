package com.bank.business.usecase

import com.bank.business.contract.GetCreditAccounts
import com.bank.business.contract.GetCustomerBasicInfo
import com.bank.business.contract.GetOverduePayments
import com.bank.business.entities.ShowCustomerCreditScoreSummaryRequest
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse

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
        TODO()
        // return ShowCustomerCreditScoreSummaryResponse.eligible(summary)
    }
}
