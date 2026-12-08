package com.bank.model;

import com.bank.exception.InsufficientFundsException;
import com.bank.util.InputValidator;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Current account implementation supporting a configurable overdraft limit.
 */
public class CurrentAccount extends Account {

    public static final BigDecimal DEFAULT_OVERDRAFT_LIMIT = new BigDecimal("1000.00");

    private final BigDecimal overdraftLimit;

    /**
     * Creates a current account using the default overdraft limit.
     */
    public CurrentAccount(String accountNumber, String accountHolderName, BigDecimal initialDeposit) {
        this(accountNumber, accountHolderName, initialDeposit, DEFAULT_OVERDRAFT_LIMIT);
    }

    /**
     * Overloaded constructor allowing a custom configurable overdraft limit.
     */
    public CurrentAccount(String accountNumber,
                          String accountHolderName,
                          BigDecimal initialDeposit,
                          BigDecimal overdraftLimit) {
        super(accountNumber, accountHolderName, initialDeposit);
        this.overdraftLimit = InputValidator.validateNonNegativeAmount(overdraftLimit, "Overdraft limit");
    }

    /**
     * Overloaded constructor for restoring a persisted current account from storage.
     */
    public CurrentAccount(String accountNumber,
                          String accountHolderName,
                          BigDecimal balance,
                          AccountStatus status,
                          LocalDateTime createdAt,
                          LocalDateTime closedAt,
                          BigDecimal overdraftLimit) {
        super(accountNumber, accountHolderName, balance, status, createdAt, closedAt);
        this.overdraftLimit = InputValidator.validateNonNegativeAmount(overdraftLimit, "Overdraft limit");
    }

    public BigDecimal getOverdraftLimit() {
        return overdraftLimit;
    }

    @Override
    public AccountType getAccountType() {
        return AccountType.CURRENT;
    }

    @Override
    protected void validateWithdrawal(BigDecimal amount) {
        BigDecimal projectedBalance = getBalance().subtract(amount);
        BigDecimal minimumAllowedBalance = overdraftLimit.negate();
        if (projectedBalance.compareTo(minimumAllowedBalance) < 0) {
            throw new InsufficientFundsException(
                    "Withdrawal denied: exceeds overdraft limit of "
                            + InputValidator.formatCurrency(overdraftLimit)
                            + ". Maximum withdrawable amount: "
                            + InputValidator.formatCurrency(getAvailableFunds()));
        }
    }

    @Override
    public BigDecimal getAvailableFunds() {
        if (!isActive()) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal totalAvailable = getBalance().add(overdraftLimit);
        return totalAvailable.compareTo(BigDecimal.ZERO) > 0
                ? totalAvailable
                : BigDecimal.ZERO.setScale(2);
    }

    @Override
    public BigDecimal getPolicyLimit() {
        return overdraftLimit;
    }

    @Override
    public String getAccountSpecificSummary() {
        return "Overdraft Limit  : " + InputValidator.formatCurrency(overdraftLimit);
    }
}
