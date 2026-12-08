package com.bank.exception;

/**
 * Thrown when a requested bank account cannot be found.
 */
public class AccountNotFoundException extends BankException {

    public AccountNotFoundException(String message) {
        super(message);
    }

    public AccountNotFoundException(String accountNumber, boolean byAccountNumber) {
        super(byAccountNumber
                ? "Account not found with account number: " + accountNumber
                : accountNumber);
    }
}
