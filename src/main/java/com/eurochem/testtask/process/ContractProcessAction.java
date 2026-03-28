package com.eurochem.testtask.process;

/**
 * Contract task action codes.
 */
public final class ContractProcessAction {

    private ContractProcessAction() {
    }

    /** Performer: submit for customer approval. */
    public static final String SEND_TO_APPROVAL = "SEND_TO_APPROVAL";
    /** Performer: cancel while contract is NEW. */
    public static final String CANCEL_NEW = "CANCEL_NEW";
    /** Customer: approve -> ACTIVE. */
    public static final String CUSTOMER_APPROVE = "CUSTOMER_APPROVE";
    /** Customer: send back to NEW. */
    public static final String CUSTOMER_REWORK = "CUSTOMER_REWORK";
    /** Performer: close contract when all stages completed. */
    public static final String COMPLETE_CONTRACT = "COMPLETE_CONTRACT";
}
