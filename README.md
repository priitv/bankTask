# ShowCustomerCreditScoreSummary — Business Layer Task

This repository contains a simplified Clean Architecture setup focused on the business layer. Your task is to implement the `ShowCustomerCreditScoreSummaryUseCase.invoke` method and add or adjust unit tests to validate the business logic.

We use layered modules:  
- api (out of scope here)  
- business (this project)  
- repository (abstract contracts only; concrete implementations are injected elsewhere)  

You will implement one use case in the business layer and write unit tests using mocks/fakes for repository contracts.

## Objective

Implement the business-layer use case `ShowCustomerCreditScoreSummaryUseCase` to compute and return a customer’s credit score summary. The data comes from repository contracts via dependency injection. You must:  
- Implement `invoke(request)` method (business logic + orchestration)  
- Ensure eligibility checks are applied  
- Delegate scoring to the provided `CreditScoreCalculator`  
- Map the calculator result to the response DTO  
- Write unit tests for the use case (Mockito/JUnit), covering key scenarios  

The repository interfaces are functional (single method) and provided in the `contract` package.

## Domain and Rules

The use case computes a credit score and a summary using data from repositories.

Eligibility prerequisites:  
- Must be KYC Verified, else return NotEligible with reason `KYC_NOT_VERIFIED`  
- Must have at least one credit account, else return NotEligible with reason `NO_CREDIT_HISTORY`  

```
# CreditScoreCalculator rules not required to understand for task implementation, but provided for context:
Scoring (handled inside `CreditScoreCalculator`):  
- Base score: 600  
- Account mix bonus:  
    - +20 if CARD and LOAN present  
    - +40 if CARD, LOAN, and MORTGAGE present  
- Utilization penalties (CARD accounts only, ACTIVE only, with positive creditLimit):  
    - utilization = `currentBalance / creditLimit`  
    - utilization > 0.8: -30  
    - 0.5 <= utilization <= 0.8: -10  
- Overdue payment penalties:  
    - daysLate >= 90: -60  
    - 30 <= daysLate < 90: -25  
    - 10 <= daysLate < 30: -10  
- Default status penalty:  
    - Each `DEFAULT` account: -100  
- Floor and ceiling:  
    - Floor at 300, cap at 850  

Edge cases:  
- If `creditLimit` is null or <= 0, skip utilization calculation for that card  
- CLOSED cards do not accrue utilization penalties, but they count towards account mix presence  
- Empty overdue payments list yields zero overdue payment penalty  
- Floor and ceiling enforced  
- Dates are informational; no time-decay rule  
```

## Your Tasks

1) Implement the `invoke` method in:  
    - `src/main/java/com/bank/business/usecase/ShowCustomerCreditScoreSummaryUseCase.java`  
    - Responsibilities:  
        - Fetch data via contracts  
        - Apply eligibility rules  
        - Delegate to `CreditScoreCalculator`  
        - Map the calculator result into `ShowCustomerCreditScoreSummaryResponse`  
        - Avoid leaking repository types into the response — use DTOs in `entities`  
  
2) Write unit tests for the use case with Mockito (JUnit 5):  
    - Location: `src/test/java/com/bank/business/usecase/ShowCustomerCreditScoreSummaryUseCaseTest.java`  

## Acceptance Criteria

- `invoke(request)` implements eligibility, orchestration, and mapping correctly  
- All specified tests pass (`gradle test`)  
- No changes to repository contracts or external layers required  
- Code is clean, readable, and follows the current package structure  
- Tests use Mockito for repository fakes and assert on the response DTO  

## Running Tests

- Gradle: `./gradlew test`

## Notes

- This task intentionally isolates business logic from IO concerns.  
- Real repository implementations and API adapters are out of scope here and would be injected in production code.  
- If you disagree with any rule or see ambiguity, propose a refactoring and explain trade-offs during the session.  
