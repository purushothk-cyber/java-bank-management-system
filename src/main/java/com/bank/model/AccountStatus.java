package com.bank.model;

/**
 * Lifecycle status of a bank account.
 */
public enum AccountStatus {
    ACTIVE("Active"),
    CLOSED("Closed");

    private final String displayName;

    AccountStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
