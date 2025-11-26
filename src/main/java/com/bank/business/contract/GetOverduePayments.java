package com.bank.business.contract;

import com.bank.business.entities.OverduePayment;

import java.util.List;

/**
 * Functional interface for fetching a customer's payment delinquencies.
 */
@FunctionalInterface
public interface GetOverduePayments {
    List<OverduePayment> invoke(String customerId);
}
