package com.eurochem.testtask.process;

/**
 * Step codes for open {@link com.eurochem.testtask.entity.ProcessTask} rows on a contract.
 */
public final class ContractProcessStep {

    private ContractProcessStep() {
    }

    public static final String PERFORMER_INITIAL = "CONTRACT_PERFORMER_INITIAL";
    public static final String CUSTOMER_REVIEW = "CONTRACT_CUSTOMER_REVIEW";
    public static final String PERFORMER_CLOSE = "CONTRACT_PERFORMER_CLOSE";
}
