package com.bank.business.entities;

public record ShowCustomerCreditScoreSummaryResponse(
        Status status,
        Reason reason,
        Summary summary
) {
    public enum Status {
        ELIGIBLE,
        NOT_ELIGIBLE
    }

    public enum Reason {
        KYC_NOT_VERIFIED,
        NO_CREDIT_HISTORY
    }

    public record Accounts(
            int cardCount,
            int loanCount,
            int mortgageCount
    ) {
    }

    public record Bonuses(
            int accountMixBonus
    ) {
    }

    public record Penalties(
            int utilizationPenalty,
            int overduePaymentPenalty,
            int defaultPenalty
    ) {
    }

    public record Summary(
            Accounts accounts,
            Bonuses bonuses,
            Penalties penalties,
            int finalScore
    ) {
    }

    public static ShowCustomerCreditScoreSummaryResponse notEligible(Reason reason) {
        return new ShowCustomerCreditScoreSummaryResponse(Status.NOT_ELIGIBLE, reason, null);
    }

    public static ShowCustomerCreditScoreSummaryResponse eligible(Summary summary) {
        return new ShowCustomerCreditScoreSummaryResponse(Status.ELIGIBLE, null, summary);
    }
}
