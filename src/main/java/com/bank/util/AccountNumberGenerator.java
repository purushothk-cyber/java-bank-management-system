package com.bank.util;

import java.util.Collection;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe unique account number generator that preserves sequence continuity across restarts.
 */
public class AccountNumberGenerator {

    public static final String PREFIX = "ACC";
    private static final long DEFAULT_START_SEQUENCE = 100001L;

    private final AtomicLong sequence;

    /**
     * Creates a generator starting at the default sequence number.
     */
    public AccountNumberGenerator() {
        this(DEFAULT_START_SEQUENCE);
    }

    /**
     * Creates a generator starting at the specified sequence number.
     */
    public AccountNumberGenerator(long initialNextSequence) {
        if (initialNextSequence < 1L) {
            throw new IllegalArgumentException("Initial sequence must be positive.");
        }
        this.sequence = new AtomicLong(initialNextSequence);
    }

    /**
     * Generates the next unique account number (e.g., ACC100001).
     */
    public String generate() {
        return PREFIX + sequence.getAndIncrement();
    }

    /**
     * Advances the generator past any existing persisted account numbers to prevent collisions.
     *
     * @param existingAccountNumbers existing account numbers loaded from storage
     */
    public void syncWithExistingAccountNumbers(Collection<String> existingAccountNumbers) {
        if (existingAccountNumbers == null || existingAccountNumbers.isEmpty()) {
            return;
        }
        long maxSuffix = sequence.get() - 1L;
        for (String accountNumber : existingAccountNumbers) {
            if (accountNumber != null && accountNumber.startsWith(PREFIX)) {
                String numericPart = accountNumber.substring(PREFIX.length());
                try {
                    long parsed = Long.parseLong(numericPart);
                    if (parsed > maxSuffix) {
                        maxSuffix = parsed;
                    }
                } catch (NumberFormatException ignored) {
                    // Custom non-numeric account numbers do not affect sequence calculation.
                }
            }
        }
        final long nextCandidate = maxSuffix + 1L;
        sequence.updateAndGet(current -> Math.max(current, nextCandidate));
    }
}
