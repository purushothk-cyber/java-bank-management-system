package com.bank.util;

import com.bank.exception.InvalidAmountException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Utility methods for validating and normalizing user inputs and monetary values.
 */
public final class InputValidator {

    private static final int MONETARY_SCALE = 2;

    private InputValidator() {
    }

    /**
     * Validates that a monetary amount is strictly positive and has at most 2 decimal places.
     *
     * @param amount amount to validate
     * @return normalized BigDecimal with scale 2
     */
    public static BigDecimal validatePositiveAmount(BigDecimal amount) {
        BigDecimal normalized = normalizeMonetaryAmount(amount);
        if (normalized.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Amount must be greater than zero.");
        }
        return normalized;
    }

    /**
     * Validates that a monetary amount is zero or positive and has at most 2 decimal places.
     *
     * @param amount amount to validate
     * @param fieldName label used in validation errors
     * @return normalized BigDecimal with scale 2
     */
    public static BigDecimal validateNonNegativeAmount(BigDecimal amount, String fieldName) {
        BigDecimal normalized = normalizeMonetaryAmount(amount);
        if (normalized.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidAmountException(fieldName + " cannot be negative.");
        }
        return normalized;
    }

    /**
     * Normalizes a non-null BigDecimal to scale 2, rejecting values with more than 2 fractional digits.
     *
     * @param amount raw BigDecimal
     * @return scaled BigDecimal
     */
    public static BigDecimal normalizeMonetaryAmount(BigDecimal amount) {
        if (amount == null) {
            throw new InvalidAmountException("Amount cannot be null.");
        }
        BigDecimal stripped = amount.stripTrailingZeros();
        if (stripped.scale() > MONETARY_SCALE) {
            throw new InvalidAmountException("Amount cannot have more than 2 decimal places.");
        }
        return amount.setScale(MONETARY_SCALE, RoundingMode.UNNECESSARY);
    }

    /**
     * Parses a monetary string into a validated positive BigDecimal.
     */
    public static BigDecimal parsePositiveAmount(String rawAmount) {
        return validatePositiveAmount(parseRawBigDecimal(rawAmount));
    }

    /**
     * Parses a monetary string into a validated non-negative BigDecimal.
     */
    public static BigDecimal parseNonNegativeAmount(String rawAmount, String fieldName) {
        return validateNonNegativeAmount(parseRawBigDecimal(rawAmount), fieldName);
    }

    private static BigDecimal parseRawBigDecimal(String rawAmount) {
        if (rawAmount == null || rawAmount.isBlank()) {
            throw new InvalidAmountException("Amount cannot be empty.");
        }
        try {
            return new BigDecimal(rawAmount.trim());
        } catch (NumberFormatException ex) {
            throw new InvalidAmountException("Invalid monetary amount format: " + rawAmount.trim());
        }
    }

    /**
     * Validates and trims an account holder name.
     */
    public static String validateHolderName(String holderName) {
        if (holderName == null || holderName.isBlank()) {
            throw new IllegalArgumentException("Account holder name cannot be empty.");
        }
        String trimmed = holderName.trim();
        if (trimmed.length() < 2 || trimmed.length() > 100) {
            throw new IllegalArgumentException("Account holder name must be between 2 and 100 characters.");
        }
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (Character.isISOControl(ch)) {
                throw new IllegalArgumentException("Account holder name contains invalid control characters.");
            }
        }
        return trimmed;
    }

    /**
     * Validates and normalizes an account number (trimmed and uppercased).
     */
    public static String validateAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.isBlank()) {
            throw new IllegalArgumentException("Account number cannot be empty.");
        }
        return accountNumber.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * Parses a menu integer choice, returning -1 when invalid.
     */
    public static int parseMenuChoice(String rawChoice) {
        if (rawChoice == null || rawChoice.isBlank()) {
            return -1;
        }
        try {
            return Integer.parseInt(rawChoice.trim());
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /**
     * Formats a monetary BigDecimal for display.
     */
    public static String formatCurrency(BigDecimal amount) {
        BigDecimal safe = amount == null ? BigDecimal.ZERO : amount;
        NumberFormat format = NumberFormat.getCurrencyInstance(Locale.US);
        return format.format(safe);
    }
}
