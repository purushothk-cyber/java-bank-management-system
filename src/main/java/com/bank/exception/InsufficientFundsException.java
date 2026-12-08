package com.bank.exception;

/**
 * Thrown when an operation cannot proceed due to insufficient funds or limit restrictions.
 */
public class InsufficientFundsException extends BankException {

    public InsufficientFundsException(String message) {
        super(message);
    }
}
