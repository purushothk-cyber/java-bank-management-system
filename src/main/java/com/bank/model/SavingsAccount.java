package com.bank.model;

import com.bank.exception.InsufficientFundsException;
import com.bank.util.InputValidator;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Savings account implementation enforcing non-negative balances and a configurable minimum balance.
 */
public class SavingsAccount extends Account {

    public static final BigDecimal DEFAULT_MINIMUM_BALANCE = new BigDecimal("500.00");

    private final BigDecimal minimumBalance;

    /**
     * Creates a savings account using the default minimum balance requirement.
     */
    public SavingsAccount(String accountNumber, String accountHolderName, BigDecimal initialDeposit) {
        this(accountNumber, accountHolderName, initialDeposit, DEFAULT_MINIMUM_BALANCE);
    }

    /**
     * Overloaded constructor allowing a custom configurable minimum balance.
     */
    public SavingsAccount(String accountNumber,
                          String accountHolderName,
                          BigDecimal initialDeposit,
                          BigDecimal minimumBalance) {
        super(accountNumber, accountHolderName, initialDeposit);
        this.minimumBalance = InputValidator.validateNonNegativeAmount(minimumBalance, "Minimum balance");
        if (getBalance().compareTo(this.minimumBalance) < 0) {
            throw new InsufficientFundsException(
                    "Initial deposit (" + InputValidator.formatCurrency(getBalance())
                            + ") must be at least the minimum balance ("
                            + InputValidator.formatCurrency(this.minimumBalance) + ").");
        }
    }

    /**
     * Overloaded constructor for restoring a persisted savings account from storage.
     */
    public SavingsAccount(String accountNumber,
                          String accountHolderName,
                          BigDecimal balance,
                          AccountStatus status,
                          LocalDateTime createdAt,
                          LocalDateTime closedAt,
                          BigDecimal minimumBalance) {
        super(accountNumber, accountHolderName, balance, status, createdAt, closedAt);
        if (getBalance().compareTo(BigDecimal.ZERO) < 0) {
            throw new InsufficientFundsException("Persisted savings account cannot have a negative balance.");
        }
        this.minimumBalance = InputValidator.validateNonNegativeAmount(minimumBalance, "Minimum balance");
    }

    public BigDecimal getMinimumBalance() {
        return minimumBalance;
    }

    @Override
    public AccountType getAccountType() {
        return AccountType.SAVINGS;
    }

    @Override
    protected void validateWithdrawal(BigDecimal amount) {
        BigDecimal projectedBalance = getBalance().subtract(amount);
        if (projectedBalance.compareTo(BigDecimal.ZERO) < 0) {
            throw new InsufficientFundsException(
                    "Insufficient funds in Savings Account " + getAccountNumber()
                            + ". Available balance: " + InputValidator.formatCurrency(getBalance()));
        }
        if (projectedBalance.compareTo(minimumBalance) < 0) {
            throw new InsufficientFundsException(
                    "Withdrawal denied: balance cannot fall below the minimum balance of "
                            + InputValidator.formatCurrency(minimumBalance)
                            + ". Maximum withdrawable amount: "
                            + InputValidator.formatCurrency(getAvailableFunds()));
        }
    }

    @Override
    public BigDecimal getAvailableFunds() {
        if (!isActive()) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal withdrawable = getBalance().subtract(minimumBalance);
        return withdrawable.compareTo(BigDecimal.ZERO) > 0
                ? withdrawable
                : BigDecimal.ZERO.setScale(2);
    }

    @Override
    public BigDecimal getPolicyLimit() {
        return minimumBalance;
    }

    @Override
    public String getAccountSpecificSummary() {
        return "Minimum Balance  : " + InputValidator.formatCurrency(minimumBalance);
    }
}
