package com.bank.model;

import com.bank.util.InputValidator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable ledger record representing a banking transaction on an account.
 */
public class Transaction {

    private static final DateTimeFormatter DISPLAY_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String transactionId;
    private final String accountNumber;
    private final TransactionType type;
    private final BigDecimal amount;
    private final BigDecimal balanceAfter;
    private final String relatedAccountNumber;
    private final String description;
    private final LocalDateTime timestamp;

    /**
     * Creates a transaction without a counterparty account.
     */
    public Transaction(String accountNumber,
                       TransactionType type,
                       BigDecimal amount,
                       BigDecimal balanceAfter,
                       String description) {
        this(accountNumber, type, amount, balanceAfter, null, description);
    }

    /**
     * Overloaded constructor creating a new transaction with an optional related account number.
     */
    public Transaction(String accountNumber,
                       TransactionType type,
                       BigDecimal amount,
                       BigDecimal balanceAfter,
                       String relatedAccountNumber,
                       String description) {
        this(
                "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                accountNumber,
                type,
                amount,
                balanceAfter,
                relatedAccountNumber,
                description,
                LocalDateTime.now()
        );
    }

    /**
     * Overloaded constructor for restoring a persisted transaction from storage.
     */
    public Transaction(String transactionId,
                       String accountNumber,
                       TransactionType type,
                       BigDecimal amount,
                       BigDecimal balanceAfter,
                       String relatedAccountNumber,
                       String description,
                       LocalDateTime timestamp) {
        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException("Transaction ID cannot be empty.");
        }
        this.transactionId = transactionId.trim();
        this.accountNumber = InputValidator.validateAccountNumber(accountNumber);
        this.type = Objects.requireNonNull(type, "Transaction type cannot be null.");
        this.amount = InputValidator.validateNonNegativeAmount(amount, "Transaction amount");
        this.balanceAfter = InputValidator.normalizeMonetaryAmount(balanceAfter);
        this.relatedAccountNumber = (relatedAccountNumber == null || relatedAccountNumber.isBlank())
                ? null
                : InputValidator.validateAccountNumber(relatedAccountNumber);
        this.description = description == null ? "" : description.trim();
        this.timestamp = Objects.requireNonNull(timestamp, "Timestamp cannot be null.");
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public TransactionType getType() {
        return type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public String getRelatedAccountNumber() {
        return relatedAccountNumber;
    }

    public String getDescription() {
        return description;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getFormattedSummary() {
        String related = relatedAccountNumber == null ? "-" : relatedAccountNumber;
        return String.format("%-12s | %-19s | %-14s | %12s | %12s | %-10s | %s",
                transactionId,
                timestamp.format(DISPLAY_DATE_FORMAT),
                type.getDisplayName(),
                InputValidator.formatCurrency(amount),
                InputValidator.formatCurrency(balanceAfter),
                related,
                description);
    }
}
