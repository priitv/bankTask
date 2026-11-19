package com.bank.business.usecase

import com.bank.business.contract.GetCreditAccounts
import com.bank.business.contract.GetCustomerBasicInfo
import com.bank.business.contract.GetOverduePayments
import com.bank.business.entities.AccountStatus
import com.bank.business.entities.AccountType
import com.bank.business.entities.CreditAccount
import com.bank.business.entities.CustomerBasicInfo
import com.bank.business.entities.OverduePayment
import com.bank.business.entities.KycStatus
import com.bank.business.entities.Money
import com.bank.business.entities.ShowCustomerCreditScoreSummaryRequest
import com.bank.business.entities.ShowCustomerCreditScoreSummaryResponse
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.mockito.kotlin.whenever
import java.time.LocalDate

internal class ShowCustomerCreditScoreSummaryUseCaseKtTest {
    private val getCustomerBasicInfo: GetCustomerBasicInfo = mock()
    private val getCreditAccounts: GetCreditAccounts = mock()
    private val getOverduePayments: GetOverduePayments = mock()

    private lateinit var useCase: ShowCustomerCreditScoreSummaryUseCaseKt

    @BeforeEach
    fun setUp() {
        useCase = ShowCustomerCreditScoreSummaryUseCaseKt(
            getCustomerBasicInfo, getCreditAccounts, getOverduePayments
        )
    }

    @Test
    fun testKycNotVerifiedReturnsNotEligible() {
        whenever(getCustomerBasicInfo.invoke(anyString()))
            .thenReturn(CustomerBasicInfo("John Doe", LocalDate.of(1990, 1, 1), KycStatus.UNVERIFIED))

        val response = useCase.invoke(ShowCustomerCreditScoreSummaryRequest("CUST-1"))

        assertEquals(ShowCustomerCreditScoreSummaryResponse.Status.NOT_ELIGIBLE, response.status)
        assertEquals(ShowCustomerCreditScoreSummaryResponse.Reason.KYC_NOT_VERIFIED, response.reason)
        assertNull(response.summary)

        verify(getCustomerBasicInfo, times(1)).invoke("CUST-1")
        verify(getCreditAccounts, never()).invoke(anyString())
        verify(getOverduePayments, never())
            .invoke(anyString())

        response.status.shouldBe(ShowCustomerCreditScoreSummaryResponse.Status.NOT_ELIGIBLE)
    }

    @Test
    fun testNoCreditHistoryReturnsNotEligible() {
        whenever<CustomerBasicInfo?>(getCustomerBasicInfo.invoke(anyString()))
            .thenReturn(CustomerBasicInfo("Jane Doe", LocalDate.of(1988, 5, 10), KycStatus.VERIFIED))
        whenever<MutableList<CreditAccount?>?>(getCreditAccounts.invoke(anyString()))
            .thenReturn(mutableListOf())

        val response = useCase.invoke(ShowCustomerCreditScoreSummaryRequest("CUST-2"))

        assertEquals(ShowCustomerCreditScoreSummaryResponse.Status.NOT_ELIGIBLE, response.status)
        assertEquals(ShowCustomerCreditScoreSummaryResponse.Reason.NO_CREDIT_HISTORY, response.reason)
        assertNull(response.summary)

        verify(getCustomerBasicInfo, times(1)).invoke("CUST-2")
        verify(getCreditAccounts, times(1)).invoke("CUST-2")
        verify(getOverduePayments, never())
            .invoke(anyString())
    }

    @Test
    fun testAccountMixBonusApplied_CardAndLoan() {
        whenever<CustomerBasicInfo?>(getCustomerBasicInfo.invoke(anyString()))
            .thenReturn(CustomerBasicInfo("Alex", LocalDate.of(1992, 3, 3), KycStatus.VERIFIED))
        whenever<MutableList<CreditAccount?>?>(getCreditAccounts.invoke(anyString()))
            .thenReturn(
                mutableListOf(
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(100.0),
                        Money.of(1000.0),
                        AccountStatus.ACTIVE
                    ),
                    CreditAccount(
                        AccountType.LOAN,
                        LocalDate.now().minusYears(1),
                        Money.of(5000.0),
                        null,
                        AccountStatus.ACTIVE
                    )
                )
            )
        whenever<MutableList<OverduePayment?>?>(getOverduePayments.invoke(anyString()))
            .thenReturn(
                mutableListOf()
            )

        val response = useCase.invoke(ShowCustomerCreditScoreSummaryRequest("CUST-3"))

        assertEquals(ShowCustomerCreditScoreSummaryResponse.Status.ELIGIBLE, response.status)
        val summary = response.summary
        assertNotNull(summary)

        // Base 600 + mix bonus 20 = 620
        assertEquals(20, summary.bonuses.accountMixBonus)
        assertEquals(0, summary.penalties.utilizationPenalty)
        assertEquals(0, summary.penalties.overduePaymentPenalty)
        assertEquals(0, summary.penalties.defaultPenalty)
        assertEquals(620, summary.finalScore)

        assertEquals(1, summary.accounts.cardCount)
        assertEquals(1, summary.accounts.loanCount)
        assertEquals(0, summary.accounts.mortgageCount)
    }

    @Test
    fun testAccountMixBonusApplied_CardLoanMortgage() {
        whenever<CustomerBasicInfo?>(getCustomerBasicInfo.invoke(anyString()))
            .thenReturn(CustomerBasicInfo("Taylor", LocalDate.of(1995, 7, 7), KycStatus.VERIFIED))
        whenever<MutableList<CreditAccount?>?>(getCreditAccounts.invoke(anyString()))
            .thenReturn(
                mutableListOf(
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(100.0),
                        Money.of(1000.0),
                        AccountStatus.ACTIVE
                    ),
                    CreditAccount(
                        AccountType.LOAN,
                        LocalDate.now().minusYears(2),
                        Money.of(3000.0),
                        null,
                        AccountStatus.ACTIVE
                    ),
                    CreditAccount(
                        AccountType.MORTGAGE,
                        LocalDate.now().minusYears(5),
                        Money.of(120000.0),
                        null,
                        AccountStatus.ACTIVE
                    )
                )
            )
        whenever<MutableList<OverduePayment?>?>(getOverduePayments.invoke(anyString()))
            .thenReturn(
                mutableListOf()
            )

        val response = useCase.invoke(ShowCustomerCreditScoreSummaryRequest("CUST-4"))

        assertEquals(ShowCustomerCreditScoreSummaryResponse.Status.ELIGIBLE, response.status)
        val summary = response.summary
        assertNotNull(summary)

        // Base 600 + mix bonus 40 = 640
        assertEquals(40, summary.bonuses.accountMixBonus)
        assertEquals(640, summary.finalScore)
        assertEquals(1, summary.accounts.cardCount)
        assertEquals(1, summary.accounts.loanCount)
        assertEquals(1, summary.accounts.mortgageCount)
    }

    @Test
    fun testUtilizationPenaltyThresholds() {
        whenever<CustomerBasicInfo?>(getCustomerBasicInfo.invoke(anyString()))
            .thenReturn(CustomerBasicInfo("Morgan", LocalDate.of(1980, 11, 11), KycStatus.VERIFIED))
        whenever<MutableList<CreditAccount?>?>(getCreditAccounts.invoke(anyString()))
            .thenReturn(
                mutableListOf( // utilization = 900 / 1000 = 0.9 -> -30
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(900.0),
                        Money.of(1000.0),
                        AccountStatus.ACTIVE
                    ),  // utilization = 600 / 1000 = 0.6 -> -10
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(600.0),
                        Money.of(1000.0),
                        AccountStatus.ACTIVE
                    ),  // utilization = 400 / 1000 = 0.4 -> 0
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(400.0),
                        Money.of(1000.0),
                        AccountStatus.ACTIVE
                    ),  // CLOSED card ignored for utilization
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(1000.0),
                        Money.of(1000.0),
                        AccountStatus.CLOSED
                    ),  // LOAN type ignored for utilization
                    CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(5000.0), null, AccountStatus.ACTIVE)
                )
            )
        whenever<MutableList<OverduePayment?>?>(getOverduePayments.invoke(anyString()))
            .thenReturn(
                mutableListOf()
            )

        val response = useCase.invoke(ShowCustomerCreditScoreSummaryRequest("CUST-5"))

        val summary = response.summary
        assertNotNull(summary)

        // Base 600 + mix bonus 20 (CARD + LOAN present) - utilization penalties (30 + 10) = 580
        assertEquals(20, summary.bonuses.accountMixBonus)
        assertEquals(40, summary.penalties.utilizationPenalty)
        assertEquals(0, summary.penalties.overduePaymentPenalty)
        assertEquals(0, summary.penalties.defaultPenalty)
        assertEquals(580, summary.finalScore)
    }

    @Test
    fun testDelinquencyPenaltiesAccumulate() {
        whenever<CustomerBasicInfo?>(getCustomerBasicInfo.invoke(anyString()))
            .thenReturn(CustomerBasicInfo("Sam", LocalDate.of(1975, 2, 2), KycStatus.VERIFIED))
        whenever<MutableList<CreditAccount?>?>(getCreditAccounts.invoke(anyString()))
            .thenReturn(
                mutableListOf(
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(100.0),
                        Money.of(1000.0),
                        AccountStatus.ACTIVE
                    )
                )
            )
        whenever<MutableList<OverduePayment?>?>(getOverduePayments.invoke(anyString()))
            .thenReturn(
                mutableListOf(
                    OverduePayment(95, LocalDate.now().minusDays(10)),  // -60
                    OverduePayment(45, LocalDate.now().minusDays(30)),  // -25
                    OverduePayment(15, LocalDate.now().minusDays(60)) // -10
                )
            )

        val response = useCase.invoke(ShowCustomerCreditScoreSummaryRequest("CUST-6"))

        val summary = response.summary
        assertNotNull(summary)

        // Base 600 + mix bonus 0 (no LOAN) - penalties (60 + 25 + 10 = 95) = 505
        assertEquals(0, summary.bonuses.accountMixBonus)
        assertEquals(95, summary.penalties.overduePaymentPenalty)
        assertEquals(0, summary.penalties.utilizationPenalty)
        assertEquals(0, summary.penalties.defaultPenalty)
        assertEquals(505, summary.finalScore)
    }

    @Test
    fun testDefaultPenaltyApplied() {
        whenever<CustomerBasicInfo?>(getCustomerBasicInfo.invoke(anyString()))
            .thenReturn(CustomerBasicInfo("Riley", LocalDate.of(1999, 9, 9), KycStatus.VERIFIED))
        whenever<MutableList<CreditAccount?>?>(getCreditAccounts.invoke(anyString()))
            .thenReturn(
                mutableListOf(
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(100.0),
                        Money.of(1000.0),
                        AccountStatus.DEFAULT
                    ),
                    CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(2000.0), null, AccountStatus.DEFAULT),
                    CreditAccount(AccountType.MORTGAGE, LocalDate.now(), Money.of(150000.0), null, AccountStatus.ACTIVE)
                )
            )
        whenever<MutableList<OverduePayment?>?>(getOverduePayments.invoke(anyString()))
            .thenReturn(
                mutableListOf()
            )

        val response = useCase.invoke(ShowCustomerCreditScoreSummaryRequest("CUST-7"))

        val summary = response.summary
        assertNotNull(summary)

        // Base 600 + mix bonus 40 - default penalty 200 = 440
        assertEquals(40, summary.bonuses.accountMixBonus)
        assertEquals(200, summary.penalties.defaultPenalty)
        assertEquals(0, summary.penalties.utilizationPenalty)
        assertEquals(0, summary.penalties.overduePaymentPenalty)
        assertEquals(440, summary.finalScore)
    }

    @Test
    fun testScoreFloorCeiling() {
        whenever<CustomerBasicInfo?>(getCustomerBasicInfo.invoke(anyString()))
            .thenReturn(CustomerBasicInfo("Jordan", LocalDate.of(1985, 6, 6), KycStatus.VERIFIED))
        whenever<MutableList<CreditAccount?>?>(getCreditAccounts.invoke(anyString()))
            .thenReturn(
                mutableListOf( // multiple defaults and high utilization to drive score below floor
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(900.0),
                        Money.of(1000.0),
                        AccountStatus.DEFAULT
                    ),
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(900.0),
                        Money.of(1000.0),
                        AccountStatus.DEFAULT
                    ),
                    CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(5000.0), null, AccountStatus.DEFAULT)
                )
            )
        whenever<MutableList<OverduePayment?>?>(getOverduePayments.invoke(anyString()))
            .thenReturn(
                mutableListOf(
                    OverduePayment(120, LocalDate.now().minusDays(10)),
                    OverduePayment(45, LocalDate.now().minusDays(20))
                )
            )

        val response = useCase.invoke(ShowCustomerCreditScoreSummaryRequest("CUST-8"))

        val summary = response.summary
        assertNotNull(summary)

        // Penalties should floor to 300
        assertEquals(300, summary.finalScore)
        assertTrue(summary.penalties.defaultPenalty >= 300) // just sanity: 3 defaults → 300
        // utilization penalties: two active cards with 0.9 utilization → 60
        assertEquals(60, summary.penalties.utilizationPenalty)
        // delinquency penalties: 120 -> 60, 45 -> 25; total 85
        assertEquals(85, summary.penalties.overduePaymentPenalty)
    }

    @Test
    fun testCreditLimitMissingIgnoredForUtilization() {
        whenever<CustomerBasicInfo?>(getCustomerBasicInfo.invoke(anyString()))
            .thenReturn(CustomerBasicInfo("Casey", LocalDate.of(1991, 12, 12), KycStatus.VERIFIED))
        whenever<MutableList<CreditAccount?>?>(getCreditAccounts.invoke(anyString()))
            .thenReturn(
                mutableListOf( // CARD with null limit: utilization ignored
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(500.0),
                        null,
                        AccountStatus.ACTIVE
                    ),  // LOAN present to enable mix bonus 20
                    CreditAccount(AccountType.LOAN, LocalDate.now(), Money.of(2000.0), null, AccountStatus.ACTIVE)
                )
            )
        whenever<MutableList<OverduePayment?>?>(getOverduePayments.invoke(anyString()))
            .thenReturn(
                mutableListOf()
            )

        val response = useCase.invoke(ShowCustomerCreditScoreSummaryRequest("CUST-9"))

        val summary = response.summary
        assertNotNull(summary)

        // Base 600 + mix bonus 20, no utilization penalty due to missing limit
        assertEquals(20, summary.bonuses.accountMixBonus)
        assertEquals(0, summary.penalties.utilizationPenalty)
        assertEquals(620, summary.finalScore)
    }

    @Test
    fun testCombinationScenarioProducesExpectedBreakdown() {
        whenever<CustomerBasicInfo?>(getCustomerBasicInfo.invoke(anyString()))
            .thenReturn(CustomerBasicInfo("Pat", LocalDate.of(1993, 4, 4), KycStatus.VERIFIED))
        whenever<MutableList<CreditAccount?>?>(getCreditAccounts.invoke(anyString()))
            .thenReturn(
                mutableListOf( // CARD: 900/1000 -> -30
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(900.0),
                        Money.of(1000.0),
                        AccountStatus.ACTIVE
                    ),  // CARD: 600/1000 -> -10
                    CreditAccount(
                        AccountType.CARD,
                        LocalDate.now(),
                        Money.of(600.0),
                        Money.of(1000.0),
                        AccountStatus.ACTIVE
                    ),  // LOAN: default -> -100
                    CreditAccount(
                        AccountType.LOAN,
                        LocalDate.now(),
                        Money.of(5000.0),
                        null,
                        AccountStatus.DEFAULT
                    ),  // MORTGAGE: active
                    CreditAccount(AccountType.MORTGAGE, LocalDate.now(), Money.of(150000.0), null, AccountStatus.ACTIVE)
                )
            )
        whenever<MutableList<OverduePayment?>?>(getOverduePayments.invoke(anyString()))
            .thenReturn(
                mutableListOf(
                    OverduePayment(95, LocalDate.now().minusDays(5)),  // -60
                    OverduePayment(20, LocalDate.now().minusDays(40)) // -10
                )
            )

        val response = useCase.invoke(ShowCustomerCreditScoreSummaryRequest("CUST-10"))

        val summary = response.summary
        assertNotNull(summary)

        // Mix bonus: CARD + LOAN + MORTGAGE -> +40
        // Utilization: -30 -10 = -40
        // Delinquency: -60 -10 = -70
        // Default penalty: -100
        // Base: 600 + 40 - 40 - 70 - 100 = 430
        assertEquals(40, summary.bonuses.accountMixBonus)
        assertEquals(40, summary.penalties.utilizationPenalty)
        assertEquals(70, summary.penalties.overduePaymentPenalty)
        assertEquals(100, summary.penalties.defaultPenalty)
        assertEquals(430, summary.finalScore)

        assertEquals(2, summary.accounts.cardCount)
        assertEquals(1, summary.accounts.loanCount)
        assertEquals(1, summary.accounts.mortgageCount)
    }
}
