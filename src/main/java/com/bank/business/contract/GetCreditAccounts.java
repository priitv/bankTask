package com.bank.business.contract;

import com.bank.business.entities.CreditAccount;

import java.util.List;

/**
 * Functional interface for fetching a customer's credit accounts.
 */
@FunctionalInterface
public interface GetCreditAccounts {
    List<CreditAccount> invoke(String customerId);
}
