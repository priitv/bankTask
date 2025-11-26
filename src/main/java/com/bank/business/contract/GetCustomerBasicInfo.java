package com.bank.business.contract;

import com.bank.business.entities.CustomerBasicInfo;

/**
 * Functional interface for fetching a customer's basic info.
 */
@FunctionalInterface
public interface GetCustomerBasicInfo {
    CustomerBasicInfo invoke(String customerId);
}
