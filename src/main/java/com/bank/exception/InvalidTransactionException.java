package com.bank.exception;

/**
 * Thrown when a transaction violates business rules (such as transferring to the same account).
 */
public class InvalidTransactionException extends BankException {

    public InvalidTransactionException(String message) {
        super(message);
    }
}
