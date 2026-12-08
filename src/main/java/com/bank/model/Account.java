package com.bank.model;

import com.bank.exception.AccountClosedException;
import com.bank.exception.InsufficientFundsException;
import com.bank.util.InputValidator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Abstract base class representing a bank account.
 * Demonstrates abstraction, encapsulation, constructor overloading, and method overloading.
 */
public abstract class Account {

    protected static final DateTimeFormatter DISPLAY_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String accountNumber;
    private String accountHolderName;
    private BigDecimal balance;
    private AccountStatus status;
    private final LocalDateTime createdAt;
    private LocalDateTime closedAt;

    /**
     * Creates a new active account with the specified initial balance.
     */
    protected Account(String accountNumber, String accountHolderName, BigDecimal initialBalance) {
        this.accountNumber = InputValidator.validateAccountNumber(accountNumber);
        this.accountHolderName = InputValidator.validateHolderName(accountHolderName);
        this.balance = InputValidator.validateNonNegativeAmount(initialBalance, "Initial balance");
        this.status = AccountStatus.ACTIVE;
        this.createdAt = LocalDateTime.now();
        this.closedAt = null;
    }

    /**
     * Overloaded constructor used when restoring an account from persistent storage.
     */
    protected Account(String accountNumber,
                      String accountHolderName,
                      BigDecimal balance,
                      AccountStatus status,
                      LocalDateTime createdAt,
                      LocalDateTime closedAt) {
        this.accountNumber = InputValidator.validateAccountNumber(accountNumber);
        this.accountHolderName = InputValidator.validateHolderName(accountHolderName);
        this.balance = InputValidator.normalizeMonetaryAmount(balance);
        this.status = Objects.requireNonNull(status, "Account status cannot be null.");
        this.createdAt = Objects.requireNonNull(createdAt, "Created timestamp cannot be null.");
        this.closedAt = closedAt;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getAccountHolderName() {
        return accountHolderName;
    }

    public void setAccountHolderName(String accountHolderName) {
        ensureActive();
        this.accountHolderName = InputValidator.validateHolderName(accountHolderName);
    }

    /**
     * Returns the current account balance. No direct setter exists to enforce encapsulation.
     */
    public BigDecimal getBalance() {
        return balance;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    /**
     * Ensures the account is active before performing a transaction.
     */
    public void ensureActive() {
        if (status == AccountStatus.CLOSED) {
            throw new AccountClosedException("Account " + accountNumber + " is closed and cannot perform operations.");
        }
    }

    /**
     * Deposits a positive monetary amount into this account.
     */
    public BigDecimal deposit(BigDecimal amount) {
        return deposit(amount, null);
    }

    /**
     * Overloaded deposit method accepting an optional transaction note.
     */
    public BigDecimal deposit(BigDecimal amount, String note) {
        ensureActive();
        BigDecimal validatedAmount = InputValidator.validatePositiveAmount(amount);
        this.balance = this.balance.add(validatedAmount);
        return this.balance;
    }

    /**
     * Withdraws a positive monetary amount following account-specific polymorphic rules.
     */
    public BigDecimal withdraw(BigDecimal amount) {
        return withdraw(amount, null);
    }

    /**
     * Overloaded withdraw method accepting an optional transaction note.
     */
    public BigDecimal withdraw(BigDecimal amount, String note) {
        ensureActive();
        BigDecimal validatedAmount = InputValidator.validatePositiveAmount(amount);
        validateWithdrawal(validatedAmount);
        this.balance = this.balance.subtract(validatedAmount);
        return this.balance;
    }

    /**
     * Closes the account if active and not overdrawn, returning any remaining positive balance.
     */
    public BigDecimal close() {
        ensureActive();
        if (balance.compareTo(BigDecimal.ZERO) < 0) {
            throw new InsufficientFundsException(
                    "Cannot close overdrawn account " + accountNumber
                            + ". Settle negative balance of " + InputValidator.formatCurrency(balance.abs()) + " first.");
        }
        BigDecimal finalPayout = balance;
        this.balance = BigDecimal.ZERO.setScale(2);
        this.status = AccountStatus.CLOSED;
        this.closedAt = LocalDateTime.now();
        return finalPayout;
    }

    /**
     * Returns the concrete type of this account.
     */
    public abstract AccountType getAccountType();

    /**
     * Enforces account-specific withdrawal constraints (polymorphic behavior).
     *
     * @param amount validated positive withdrawal amount
     */
    protected abstract void validateWithdrawal(BigDecimal amount);

    /**
     * Returns the maximum amount currently available for withdrawal.
     */
    public abstract BigDecimal getAvailableFunds();

    /**
     * Returns the primary configurable numeric policy limit (minimum balance or overdraft limit).
     */
    public abstract BigDecimal getPolicyLimit();

    /**
     * Returns human-readable account-type-specific details.
     */
    public abstract String getAccountSpecificSummary();

    /**
     * Returns formatted full details for console display.
     */
    public String getFormattedDetails() {
        StringBuilder sb = new StringBuilder();
        sb.append("Account Number   : ").append(accountNumber).append(System.lineSeparator());
        sb.append("Account Type     : ").append(getAccountType().getDisplayName()).append(System.lineSeparator());
        sb.append("Account Holder   : ").append(accountHolderName).append(System.lineSeparator());
        sb.append("Status           : ").append(status.getDisplayName()).append(System.lineSeparator());
        sb.append("Current Balance  : ").append(InputValidator.formatCurrency(balance)).append(System.lineSeparator());
        sb.append("Available Funds  : ").append(InputValidator.formatCurrency(getAvailableFunds())).append(System.lineSeparator());
        sb.append(getAccountSpecificSummary()).append(System.lineSeparator());
        sb.append("Created At       : ").append(createdAt.format(DISPLAY_DATE_FORMAT));
        if (closedAt != null) {
            sb.append(System.lineSeparator()).append("Closed At        : ").append(closedAt.format(DISPLAY_DATE_FORMAT));
        }
        return sb.toString();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Account other)) {
            return false;
        }
        return Objects.equals(accountNumber, other.accountNumber);
    }

    @Override
    public int hashCode() {
        return Objects.hash(accountNumber);
    }
}
