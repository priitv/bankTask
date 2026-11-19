package com.bank.business.usecase;

import com.bank.business.contract.GetCustomerBasicInfo;
import com.bank.business.contract.GetCreditAccounts;
import com.bank.business.contract.GetOverduePayments;
import com.bank.business.entities.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ShowCustomerCreditScoreSummaryUseCaseTest {

    private GetCustomerBasicInfo getCustomerBasicInfo;
    private GetCreditAccounts getCreditAccounts;
    private GetOverduePayments getOverduePayments;

    private ShowCustomerCreditScoreSummaryUseCase useCase;

    @BeforeEach
    void setUp() {
        getCustomerBasicInfo = Mockito.mock(GetCustomerBasicInfo.class);
        getCreditAccounts = Mockito.mock(GetCreditAccounts.class);
        getOverduePayments = Mockito.mock(GetOverduePayments.class);

        useCase = new ShowCustomerCreditScoreSummaryUseCase(
                getCustomerBasicInfo, getCreditAccounts, getOverduePayments
        );
    }

    @Test
    void testKycNotVerifiedReturnsNotEligible() {
        when(getCustomerBasicInfo.invoke(anyString()))
                .thenReturn(new CustomerBasicInfo("John Doe", LocalDate.of(1990, 1, 1), KycStatus.UNVERIFIED));

        ShowCustomerCreditScoreSummaryResponse response =
                useCase.invoke(new ShowCustomerCreditScoreSummaryRequest("CUST-1"));

        assertEquals(ShowCustomerCreditScoreSummaryResponse.Status.NOT_ELIGIBLE, response.status());
        assertEquals(ShowCustomerCreditScoreSummaryResponse.Reason.KYC_NOT_VERIFIED, response.reason());
        assertNull(response.summary());

        verify(getCustomerBasicInfo, times(1)).invoke("CUST-1");
        verify(getCreditAccounts, never()).invoke(anyString());
        verify(getOverduePayments, never()).invoke(anyString());
    }

    @Test
    void testNoCreditHistoryReturnsNotEligible() {
        when(getCustomerBasicInfo.invoke(anyString()))
                .thenReturn(new CustomerBasicInfo("Jane Doe", LocalDate.of(1988, 5, 10), KycStatus.VERIFIED));
        when(getCreditAccounts.invoke(anyString()))
                .thenReturn(Collections.emptyList());

        ShowCustomerCreditScoreSummaryResponse response =
                useCase.invoke(new ShowCustomerCreditScoreSummaryRequest("CUST-2"));

        assertEquals(ShowCustomerCreditScoreSummaryResponse.Status.NOT_ELIGIBLE, response.status());
        assertEquals(ShowCustomerCreditScoreSummaryResponse.Reason.NO_CREDIT_HISTORY, response.reason());
        assertNull(response.summary());

        verify(getCustomerBasicInfo, times(1)).invoke("CUST-2");
        verify(getCreditAccounts, times(1)).invoke("CUST-2");
        verify(getOverduePayments, never()).invoke(anyString());
    }

    @Test
    void testAccountMixBonusApplied_CardAndLoan() {
        when(getCustomerBasicInfo.invoke(anyString()))
                .thenReturn(new CustomerBasicInfo("Alex", LocalDate.of(1992, 3, 3), KycStatus.VERIFIED));
        when(getCreditAccounts.invoke(anyString()))
                .thenReturn(List.of(
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(100), Money.of(1000), AccountStatus.ACTIVE),
                        new CreditAccount(AccountType.LOAN, LocalDate.now().minusYears(1), Money.of(5000), null, AccountStatus.ACTIVE)
                ));
        when(getOverduePayments.invoke(anyString())).thenReturn(Collections.emptyList());

        ShowCustomerCreditScoreSummaryResponse response =
                useCase.invoke(new ShowCustomerCreditScoreSummaryRequest("CUST-3"));

        assertEquals(ShowCustomerCreditScoreSummaryResponse.Status.ELIGIBLE, response.status());
        ShowCustomerCreditScoreSummaryResponse.Summary summary = response.summary();
        assertNotNull(summary);

        // Base 600 + mix bonus 20 = 620
        assertEquals(20, summary.bonuses().accountMixBonus());
        assertEquals(0, summary.penalties().utilizationPenalty());
        assertEquals(0, summary.penalties().overduePaymentPenalty());
        assertEquals(0, summary.penalties().defaultPenalty());
        assertEquals(620, summary.finalScore());

        assertEquals(1, summary.accounts().cardCount());
        assertEquals(1, summary.accounts().loanCount());
        assertEquals(0, summary.accounts().mortgageCount());
    }

    @Test
    void testAccountMixBonusApplied_CardLoanMortgage() {
        when(getCustomerBasicInfo.invoke(anyString()))
                .thenReturn(new CustomerBasicInfo("Taylor", LocalDate.of(1995, 7, 7), KycStatus.VERIFIED));
        when(getCreditAccounts.invoke(anyString()))
                .thenReturn(List.of(
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(100), Money.of(1000), AccountStatus.ACTIVE),
                        new CreditAccount(AccountType.LOAN, LocalDate.now().minusYears(2), Money.of(3000), null, AccountStatus.ACTIVE),
                        new CreditAccount(AccountType.MORTGAGE, LocalDate.now().minusYears(5), Money.of(120000), null, AccountStatus.ACTIVE)
                ));
        when(getOverduePayments.invoke(anyString())).thenReturn(Collections.emptyList());

        ShowCustomerCreditScoreSummaryResponse response =
                useCase.invoke(new ShowCustomerCreditScoreSummaryRequest("CUST-4"));

        assertEquals(ShowCustomerCreditScoreSummaryResponse.Status.ELIGIBLE, response.status());
        ShowCustomerCreditScoreSummaryResponse.Summary summary = response.summary();
        assertNotNull(summary);

        // Base 600 + mix bonus 40 = 640
        assertEquals(40, summary.bonuses().accountMixBonus());
        assertEquals(640, summary.finalScore());
        assertEquals(1, summary.accounts().cardCount());
        assertEquals(1, summary.accounts().loanCount());
        assertEquals(1, summary.accounts().mortgageCount());
    }

    @Test
    void testUtilizationPenaltyThresholds() {
        when(getCustomerBasicInfo.invoke(anyString()))
                .thenReturn(new CustomerBasicInfo("Morgan", LocalDate.of(1980, 11, 11), KycStatus.VERIFIED));
        when(getCreditAccounts.invoke(anyString()))
                .thenReturn(List.of(
                        // utilization = 900 / 1000 = 0.9 -> -30
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(900), Money.of(1000), AccountStatus.ACTIVE),
                        // utilization = 600 / 1000 = 0.6 -> -10
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(600), Money.of(1000), AccountStatus.ACTIVE),
                        // utilization = 400 / 1000 = 0.4 -> 0
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(400), Money.of(1000), AccountStatus.ACTIVE),
                        // CLOSED card ignored for utilization
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(1000), Money.of(1000), AccountStatus.CLOSED),
                        // LOAN type ignored for utilization
                        new CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(5000), null, AccountStatus.ACTIVE)
                ));
        when(getOverduePayments.invoke(anyString())).thenReturn(Collections.emptyList());

        ShowCustomerCreditScoreSummaryResponse response =
                useCase.invoke(new ShowCustomerCreditScoreSummaryRequest("CUST-5"));

        ShowCustomerCreditScoreSummaryResponse.Summary summary = response.summary();
        assertNotNull(summary);

        // Base 600 + mix bonus 20 (CARD + LOAN present) - utilization penalties (30 + 10) = 580
        assertEquals(20, summary.bonuses().accountMixBonus());
        assertEquals(40, summary.penalties().utilizationPenalty());
        assertEquals(0, summary.penalties().overduePaymentPenalty());
        assertEquals(0, summary.penalties().defaultPenalty());
        assertEquals(580, summary.finalScore());
    }

    @Test
    void testDelinquencyPenaltiesAccumulate() {
        when(getCustomerBasicInfo.invoke(anyString()))
                .thenReturn(new CustomerBasicInfo("Sam", LocalDate.of(1975, 2, 2), KycStatus.VERIFIED));
        when(getCreditAccounts.invoke(anyString()))
                .thenReturn(List.of(
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(100), Money.of(1000), AccountStatus.ACTIVE)
                ));
        when(getOverduePayments.invoke(anyString()))
                .thenReturn(List.of(
                        new OverduePayment(95, LocalDate.now().minusDays(10)),  // -60
                        new OverduePayment(45, LocalDate.now().minusDays(30)),  // -25
                        new OverduePayment(15, LocalDate.now().minusDays(60))   // -10
                ));

        ShowCustomerCreditScoreSummaryResponse response =
                useCase.invoke(new ShowCustomerCreditScoreSummaryRequest("CUST-6"));

        ShowCustomerCreditScoreSummaryResponse.Summary summary = response.summary();
        assertNotNull(summary);

        // Base 600 + mix bonus 0 (no LOAN) - penalties (60 + 25 + 10 = 95) = 505
        assertEquals(0, summary.bonuses().accountMixBonus());
        assertEquals(95, summary.penalties().overduePaymentPenalty());
        assertEquals(0, summary.penalties().utilizationPenalty());
        assertEquals(0, summary.penalties().defaultPenalty());
        assertEquals(505, summary.finalScore());
    }

    @Test
    void testDefaultPenaltyApplied() {
        when(getCustomerBasicInfo.invoke(anyString()))
                .thenReturn(new CustomerBasicInfo("Riley", LocalDate.of(1999, 9, 9), KycStatus.VERIFIED));
        when(getCreditAccounts.invoke(anyString()))
                .thenReturn(List.of(
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(100), Money.of(1000), AccountStatus.DEFAULT),
                        new CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(2000), null, AccountStatus.DEFAULT),
                        new CreditAccount(AccountType.MORTGAGE, LocalDate.now(), Money.of(150000), null, AccountStatus.ACTIVE)
                ));
        when(getOverduePayments.invoke(anyString())).thenReturn(Collections.emptyList());

        ShowCustomerCreditScoreSummaryResponse response =
                useCase.invoke(new ShowCustomerCreditScoreSummaryRequest("CUST-7"));

        ShowCustomerCreditScoreSummaryResponse.Summary summary = response.summary();
        assertNotNull(summary);

        // Base 600 + mix bonus 40 - default penalty 200 = 440
        assertEquals(40, summary.bonuses().accountMixBonus());
        assertEquals(200, summary.penalties().defaultPenalty());
        assertEquals(0, summary.penalties().utilizationPenalty());
        assertEquals(0, summary.penalties().overduePaymentPenalty());
        assertEquals(440, summary.finalScore());
    }

    @Test
    void testScoreFloorCeiling() {
        when(getCustomerBasicInfo.invoke(anyString()))
                .thenReturn(new CustomerBasicInfo("Jordan", LocalDate.of(1985, 6, 6), KycStatus.VERIFIED));
        when(getCreditAccounts.invoke(anyString()))
                .thenReturn(List.of(
                        // multiple defaults and high utilization to drive score below floor
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(900), Money.of(1000), AccountStatus.DEFAULT),
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(900), Money.of(1000), AccountStatus.DEFAULT),
                        new CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(5000), null, AccountStatus.DEFAULT)
                ));
        when(getOverduePayments.invoke(anyString()))
                .thenReturn(List.of(
                        new OverduePayment(120, LocalDate.now().minusDays(10)),
                        new OverduePayment(45, LocalDate.now().minusDays(20))
                ));

        ShowCustomerCreditScoreSummaryResponse response =
                useCase.invoke(new ShowCustomerCreditScoreSummaryRequest("CUST-8"));

        ShowCustomerCreditScoreSummaryResponse.Summary summary = response.summary();
        assertNotNull(summary);

        // Penalties should floor to 300
        assertEquals(300, summary.finalScore());
        assertTrue(summary.penalties().defaultPenalty() >= 300); // just sanity: 3 defaults → 300
        // utilization penalties: two active cards with 0.9 utilization → 60
        assertEquals(60, summary.penalties().utilizationPenalty());
        // delinquency penalties: 120 -> 60, 45 -> 25; total 85
        assertEquals(85, summary.penalties().overduePaymentPenalty());
    }

    @Test
    void testCreditLimitMissingIgnoredForUtilization() {
        when(getCustomerBasicInfo.invoke(anyString()))
                .thenReturn(new CustomerBasicInfo("Casey", LocalDate.of(1991, 12, 12), KycStatus.VERIFIED));
        when(getCreditAccounts.invoke(anyString()))
                .thenReturn(List.of(
                        // CARD with null limit: utilization ignored
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(500), null, AccountStatus.ACTIVE),
                        // LOAN present to enable mix bonus 20
                        new CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(2000), null, AccountStatus.ACTIVE)
                ));
        when(getOverduePayments.invoke(anyString())).thenReturn(Collections.emptyList());

        ShowCustomerCreditScoreSummaryResponse response =
                useCase.invoke(new ShowCustomerCreditScoreSummaryRequest("CUST-9"));

        ShowCustomerCreditScoreSummaryResponse.Summary summary = response.summary();
        assertNotNull(summary);

        // Base 600 + mix bonus 20, no utilization penalty due to missing limit
        assertEquals(20, summary.bonuses().accountMixBonus());
        assertEquals(0, summary.penalties().utilizationPenalty());
        assertEquals(620, summary.finalScore());
    }

    @Test
    void testCombinationScenarioProducesExpectedBreakdown() {
        when(getCustomerBasicInfo.invoke(anyString()))
                .thenReturn(new CustomerBasicInfo("Pat", LocalDate.of(1993, 4, 4), KycStatus.VERIFIED));
        when(getCreditAccounts.invoke(anyString()))
                .thenReturn(List.of(
                        // CARD: 900/1000 -> -30
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(900), Money.of(1000), AccountStatus.ACTIVE),
                        // CARD: 600/1000 -> -10
                        new CreditAccount(AccountType.CARD, LocalDate.now(), Money.of(600), Money.of(1000), AccountStatus.ACTIVE),
                        // LOAN: default -> -100
                        new CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(5000), null, AccountStatus.DEFAULT),
                        // MORTGAGE: active
                        new CreditAccount(AccountType.MORTGAGE, LocalDate.now(), Money.of(150000), null, AccountStatus.ACTIVE)
                ));
        when(getOverduePayments.invoke(anyString()))
                .thenReturn(List.of(
                        new OverduePayment(95, LocalDate.now().minusDays(5)),   // -60
                        new OverduePayment(20, LocalDate.now().minusDays(40))   // -10
                ));

        ShowCustomerCreditScoreSummaryResponse response =
                useCase.invoke(new ShowCustomerCreditScoreSummaryRequest("CUST-10"));

        ShowCustomerCreditScoreSummaryResponse.Summary summary = response.summary();
        assertNotNull(summary);

        // Mix bonus: CARD + LOAN + MORTGAGE -> +40
        // Utilization: -30 -10 = -40
        // Delinquency: -60 -10 = -70
        // Default penalty: -100
        // Base: 600 + 40 - 40 - 70 - 100 = 430
        assertEquals(40, summary.bonuses().accountMixBonus());
        assertEquals(40, summary.penalties().utilizationPenalty());
        assertEquals(70, summary.penalties().overduePaymentPenalty());
        assertEquals(100, summary.penalties().defaultPenalty());
        assertEquals(430, summary.finalScore());

        assertEquals(2, summary.accounts().cardCount());
        assertEquals(1, summary.accounts().loanCount());
        assertEquals(1, summary.accounts().mortgageCount());
    }
}
