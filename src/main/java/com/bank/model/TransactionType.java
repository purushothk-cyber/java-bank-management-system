package com.bank.model;

/**
 * Types of transactions recorded in the bank ledger.
 */
public enum TransactionType {
    ACCOUNT_OPENED("Account Opened"),
    DEPOSIT("Deposit"),
    WITHDRAWAL("Withdrawal"),
    TRANSFER_OUT("Transfer Out"),
    TRANSFER_IN("Transfer In"),
    ACCOUNT_CLOSED("Account Closed");

    private final String displayName;

    TransactionType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
