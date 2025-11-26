package com.bank.business.usecase;

import com.bank.business.entities.AccountStatus;
import com.bank.business.entities.AccountType;
import com.bank.business.entities.CreditAccount;
import com.bank.business.entities.OverduePayment;

import java.math.BigDecimal;
import java.util.List;

final class CreditScoreCalculator {

    static final int BASE_SCORE = 600;
    static final int FLOOR = 300;
    static final int CEILING = 850;

    static final int MIX_BONUS_CARD_LOAN = 20;
    static final int MIX_BONUS_CARD_LOAN_MORTGAGE = 40;

    static final int UTIL_PENALTY_HIGH = 30;  // utilization > 0.8
    static final int UTIL_PENALTY_MEDIUM = 10; // 0.5 <= utilization <= 0.8

    static final int DELINQUENCY_90_PLUS = 60;
    static final int DELINQUENCY_30_TO_89 = 25;
    static final int DELINQUENCY_10_TO_29 = 10;

    static final int DEFAULT_PENALTY = 100;

    record Result(
            int finalScore,
            int accountMixBonus,
            int utilizationPenalty,
            int overduePaymentPenalty,
            int defaultPenalty,
            int cardCount,
            int loanCount,
            int mortgageCount
    ) {
    }

    Result calculate(List<CreditAccount> accounts, List<OverduePayment> overduePayments) {
        int score = BASE_SCORE;

        int cardCount = (int) accounts.stream().filter(a -> a.type() == AccountType.CARD).count();
        int loanCount = (int) accounts.stream().filter(a -> a.type() == AccountType.LOAN).count();
        int mortgageCount = (int) accounts.stream().filter(a -> a.type() == AccountType.MORTGAGE).count();

        int accountMixBonus = computeAccountMixBonus(cardCount, loanCount, mortgageCount);
        score += accountMixBonus;

        int utilizationPenalty = computeUtilizationPenalty(accounts);
        score -= utilizationPenalty;

        int overduePaymentPenalty = computeOverduePaymentPenalty(overduePayments);
        score -= overduePaymentPenalty;

        int defaultPenalty = computeDefaultPenalty(accounts);
        score -= defaultPenalty;

        score = Math.max(FLOOR, Math.min(CEILING, score));

        return new Result(score, accountMixBonus, utilizationPenalty, overduePaymentPenalty, defaultPenalty,
                cardCount, loanCount, mortgageCount);
    }

    private int computeAccountMixBonus(int cardCount, int loanCount, int mortgageCount) {
        boolean hasCard = cardCount > 0;
        boolean hasLoan = loanCount > 0;
        boolean hasMortgage = mortgageCount > 0;

        if (hasCard && hasLoan && hasMortgage) {
            return MIX_BONUS_CARD_LOAN_MORTGAGE;
        }
        if (hasCard && hasLoan) {
            return MIX_BONUS_CARD_LOAN;
        }
        return 0;
    }

    private int computeUtilizationPenalty(List<CreditAccount> accounts) {
        int penalty = 0;
        for (CreditAccount acc : accounts) {
            if (acc.type() != AccountType.CARD) continue;
            if (acc.status() == AccountStatus.CLOSED) continue;
            if (!acc.canComputeUtilization()) continue;

            BigDecimal bal = acc.currentBalance().amount();
            BigDecimal lim = acc.creditLimit().amount();
            if (lim.compareTo(BigDecimal.ZERO) <= 0) continue;

            BigDecimal utilization = lim.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : bal.divide(lim, 6, java.math.RoundingMode.HALF_UP);

            if (utilization.compareTo(new BigDecimal("0.80")) > 0) {
                penalty += UTIL_PENALTY_HIGH;
            } else if (utilization.compareTo(new BigDecimal("0.50")) >= 0) {
                penalty += UTIL_PENALTY_MEDIUM;
            }
        }
        return penalty;
    }

    private int computeOverduePaymentPenalty(List<OverduePayment> overduePayments) {
        int penalty = 0;
        for (OverduePayment d : overduePayments) {
            int days = d.daysLate();
            if (days >= 90) {
                penalty += DELINQUENCY_90_PLUS;
            } else if (days >= 30) {
                penalty += DELINQUENCY_30_TO_89;
            } else if (days >= 10) {
                penalty += DELINQUENCY_10_TO_29;
            }
        }
        return penalty;
    }

    private int computeDefaultPenalty(List<CreditAccount> accounts) {
        int penalty = 0;
        for (CreditAccount acc : accounts) {
            if (acc.isDefaulted()) {
                penalty += DEFAULT_PENALTY;
            }
        }
        return penalty;
    }
}
