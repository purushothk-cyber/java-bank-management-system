package com.bank.exception;

/**
 * Thrown when a monetary amount is null, non-positive, malformed, or violates scale rules.
 */
public class InvalidAmountException extends BankException {

    public InvalidAmountException(String message) {
        super(message);
    }
}
