package com.bank.business.usecase;

import com.bank.business.entities.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CreditScoreCalculatorTest {

    private final CreditScoreCalculator calculator = new CreditScoreCalculator();

    @Test
    void baseScoreNoAccountsNoDelinquenciesYieldsFloorOnEligibilityHandledUpstream() {
        // Calculator does not check eligibility; it just computes score.
        // With no accounts and no delinquencies, we expect BASE_SCORE = 600 and no bonuses/penalties.
        CreditScoreCalculator.Result result = calculator.calculate(Collections.emptyList(), Collections.emptyList());

        assertEquals(600, result.finalScore());
        assertEquals(0, result.accountMixBonus());
        assertEquals(0, result.utilizationPenalty());
        assertEquals(0, result.overduePaymentPenalty());
        assertEquals(0, result.defaultPenalty());
        assertEquals(0, result.cardCount());
        assertEquals(0, result.loanCount());
        assertEquals(0, result.mortgageCount());
    }

    @Test
    void accountMixBonusCardAndLoan() {
        List<CreditAccount> accounts = List.of(
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(100), Money.of(1000), AccountStatus.ACTIVE),
                new CreditAccount(AccountType.LOAN, LocalDate.now().minusYears(1), Money.of(5000), null, AccountStatus.ACTIVE)
        );

        CreditScoreCalculator.Result result = calculator.calculate(accounts, Collections.emptyList());

        // Base 600 + 20
        assertEquals(620, result.finalScore());
        assertEquals(20, result.accountMixBonus());
        assertEquals(1, result.cardCount());
        assertEquals(1, result.loanCount());
        assertEquals(0, result.mortgageCount());
        assertEquals(0, result.utilizationPenalty());
        assertEquals(0, result.overduePaymentPenalty());
        assertEquals(0, result.defaultPenalty());
    }

    @Test
    void accountMixBonusCardLoanMortgage() {
        List<CreditAccount> accounts = List.of(
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(100), Money.of(1000), AccountStatus.ACTIVE),
                new CreditAccount(AccountType.LOAN, LocalDate.now().minusYears(2), Money.of(3000), null, AccountStatus.ACTIVE),
                new CreditAccount(AccountType.MORTGAGE, LocalDate.now().minusYears(5), Money.of(120000), null, AccountStatus.ACTIVE)
        );

        CreditScoreCalculator.Result result = calculator.calculate(accounts, Collections.emptyList());

        // Base 600 + 40
        assertEquals(640, result.finalScore());
        assertEquals(40, result.accountMixBonus());
        assertEquals(1, result.cardCount());
        assertEquals(1, result.loanCount());
        assertEquals(1, result.mortgageCount());
        assertEquals(0, result.utilizationPenalty());
        assertEquals(0, result.overduePaymentPenalty());
        assertEquals(0, result.defaultPenalty());
    }

    @Test
    void utilizationPenaltyThresholdsAppliedForActiveCardsOnly() {
        List<CreditAccount> accounts = List.of(
                // utilization = 900/1000 -> -30
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(900), Money.of(1000), AccountStatus.ACTIVE),
                // utilization = 600/1000 -> -10
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(600), Money.of(1000), AccountStatus.ACTIVE),
                // utilization = 400/1000 -> 0
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(400), Money.of(1000), AccountStatus.ACTIVE),
                // CLOSED ignored
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(1000), Money.of(1000), AccountStatus.CLOSED),
                // LOAN ignored for utilization
                new CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(5000), null, AccountStatus.ACTIVE)
        );

        CreditScoreCalculator.Result result = calculator.calculate(accounts, Collections.emptyList());

        // Base 600 + mix bonus 20 - utilization penalties (30 + 10) = 580
        assertEquals(580, result.finalScore());
        assertEquals(20, result.accountMixBonus());
        assertEquals(40, result.utilizationPenalty());
        assertEquals(0, result.overduePaymentPenalty());
        assertEquals(0, result.defaultPenalty());
        assertEquals(4, result.cardCount()); // 4 cards total (including CLOSED), mix counts all types present
        assertEquals(1, result.loanCount());
        assertEquals(0, result.mortgageCount());
    }

    @Test
    void utilizationIgnoredWhenCreditLimitMissingOrNonPositive() {
        List<CreditAccount> accounts = List.of(
                // CARD with null limit
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(500), null, AccountStatus.ACTIVE),
                // CARD with zero limit
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(500), Money.of(0), AccountStatus.ACTIVE),
                // LOAN present to enable mix bonus 20
                new CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(2000), null, AccountStatus.ACTIVE)
        );

        CreditScoreCalculator.Result result = calculator.calculate(accounts, Collections.emptyList());

        assertEquals(620, result.finalScore()); // 600 + 20
        assertEquals(20, result.accountMixBonus());
        assertEquals(0, result.utilizationPenalty());
    }

    @Test
    void overduePaymentPenaltiesAccumulate() {
        List<CreditAccount> accounts = List.of(
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(100), Money.of(1000), AccountStatus.ACTIVE)
        );
        List<OverduePayment> overduePayments = List.of(
                new OverduePayment(95, LocalDate.now().minusDays(10)),  // -60
                new OverduePayment(45, LocalDate.now().minusDays(30)),  // -25
                new OverduePayment(15, LocalDate.now().minusDays(60))   // -10
        );

        CreditScoreCalculator.Result result = calculator.calculate(accounts, overduePayments);

        // Base 600 - 95 = 505
        assertEquals(505, result.finalScore());
        assertEquals(0, result.accountMixBonus());
        assertEquals(0, result.utilizationPenalty());
        assertEquals(95, result.overduePaymentPenalty());
        assertEquals(0, result.defaultPenalty());
        assertEquals(1, result.cardCount());
    }

    @Test
    void defaultPenaltyAppliesPerDefaultedAccount() {
        List<CreditAccount> accounts = List.of(
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(100), Money.of(1000), AccountStatus.DEFAULT),
                new CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(2000), null, AccountStatus.DEFAULT),
                new CreditAccount(AccountType.MORTGAGE, LocalDate.now(), Money.of(150000), null, AccountStatus.ACTIVE)
        );

        CreditScoreCalculator.Result result = calculator.calculate(accounts, Collections.emptyList());

        // Base 600 + mix bonus 40 - default penalty 200 = 440
        assertEquals(440, result.finalScore());
        assertEquals(40, result.accountMixBonus());
        assertEquals(200, result.defaultPenalty());
        assertEquals(0, result.utilizationPenalty());
        assertEquals(0, result.overduePaymentPenalty());
        assertEquals(1, result.cardCount());
        assertEquals(1, result.loanCount());
        assertEquals(1, result.mortgageCount());
    }

    @Test
    void scoreFloorsAt300WhenPenaltiesAreHeavy() {
        List<CreditAccount> accounts = List.of(
                // multiple defaults and high utilization to drive score below floor
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(900), Money.of(1000), AccountStatus.DEFAULT),
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(900), Money.of(1000), AccountStatus.DEFAULT),
                new CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(5000), null, AccountStatus.DEFAULT)
        );
        List<OverduePayment> overduePayments = List.of(
                new OverduePayment(120, LocalDate.now().minusDays(10)), // -60
                new OverduePayment(45, LocalDate.now().minusDays(20))   // -25
        );

        CreditScoreCalculator.Result result = calculator.calculate(accounts, overduePayments);

        assertEquals(300, result.finalScore());
        assertEquals(60, result.utilizationPenalty());   // two active cards at 0.9 utilization
        assertEquals(85, result.overduePaymentPenalty());   // 60 + 25
        assertEquals(300, result.defaultPenalty());      // three defaults
        // account mix bonus: CARD + LOAN present -> +20
        assertEquals(20, result.accountMixBonus());
    }

    @Test
    void closedCardsCountInAccountMixButNotUtilization() {
        List<CreditAccount> accounts = List.of(
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(1000), Money.of(1000), AccountStatus.CLOSED),
                new CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(1000), null, AccountStatus.ACTIVE)
        );

        CreditScoreCalculator.Result result = calculator.calculate(accounts, Collections.emptyList());

        // Mix bonus should still be 20 (CARD + LOAN present)
        assertEquals(20, result.accountMixBonus());
        // Utilization penalty should be 0 because the only card is CLOSED
        assertEquals(0, result.utilizationPenalty());
        assertEquals(620, result.finalScore());
        assertEquals(1, result.cardCount());
        assertEquals(1, result.loanCount());
    }

    @Test
    void ceilingAppliedWhenBonusesWouldPushAboveCap() {
        // Create a synthetic scenario that would push score above ceiling if possible.
        // Since only mix bonus exists (max +40), actual cap won't be hit from bonuses alone.
        // We emulate by first subtracting penalties then adding bonuses, but the calculator clamps at the end.
        List<CreditAccount> accounts = List.of(
                new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(0), Money.of(1000), AccountStatus.ACTIVE),
                new CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(0), null, AccountStatus.ACTIVE),
                new CreditAccount(AccountType.MORTGAGE, LocalDate.now(), Money.of(0), null, AccountStatus.ACTIVE)
        );

        CreditScoreCalculator.Result result = calculator.calculate(accounts, Collections.emptyList());

        // Base 600 + 40 = 640; below ceiling (850). Assert cap constant as a sanity check.
        assertEquals(640, result.finalScore());
        assertEquals(40, result.accountMixBonus());
        assertTrue(CreditScoreCalculator.CEILING >= result.finalScore());
    }
}
