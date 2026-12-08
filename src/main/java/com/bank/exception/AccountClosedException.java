package com.bank.exception;

/**
 * Thrown when an operation is attempted on a closed bank account.
 */
public class AccountClosedException extends BankException {

    public AccountClosedException(String message) {
        super(message);
    }
}
