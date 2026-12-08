package com.bank.repository;

import com.bank.exception.BankException;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.model.CurrentAccount;
import com.bank.model.SavingsAccount;
import com.bank.util.InputValidator;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Structured file-based implementation of {@link AccountRepository}.
 * Stores account records in a pipe-delimited UTF-8 file and handles missing or corrupted entries gracefully.
 */
public class FileAccountRepository implements AccountRepository {

    public static final Path DEFAULT_STORAGE_PATH = Paths.get("data", "accounts.dat");
    private static final String HEADER = "#JAVA_BANK_ACCOUNTS_V1";
    private static final int EXPECTED_FIELD_COUNT = 8;

    private final Path storageFile;
    private final Map<String, Account> accounts = new LinkedHashMap<>();
    private final List<String> loadWarnings = new ArrayList<>();

    public FileAccountRepository() {
        this(DEFAULT_STORAGE_PATH);
    }

    public FileAccountRepository(Path storageFile) {
        this.storageFile = storageFile;
        reload();
    }

    public Path getStorageFile() {
        return storageFile;
    }

    public List<String> getLoadWarnings() {
        synchronized (accounts) {
            return Collections.unmodifiableList(new ArrayList<>(loadWarnings));
        }
    }

    @Override
    public void save(Account account) {
        if (account == null) {
            throw new IllegalArgumentException("Account cannot be null.");
        }
        synchronized (accounts) {
            accounts.put(account.getAccountNumber(), account);
            persistAll();
        }
    }

    @Override
    public void saveAll(Collection<Account> accountsToSave) {
        if (accountsToSave == null) {
            return;
        }
        synchronized (accounts) {
            for (Account account : accountsToSave) {
                if (account != null) {
                    accounts.put(account.getAccountNumber(), account);
                }
            }
            persistAll();
        }
    }

    @Override
    public Optional<Account> findByAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.isBlank()) {
            return Optional.empty();
        }
        String normalized = InputValidator.validateAccountNumber(accountNumber);
        synchronized (accounts) {
            return Optional.ofNullable(accounts.get(normalized));
        }
    }

    @Override
    public List<Account> findAll() {
        synchronized (accounts) {
            return new ArrayList<>(accounts.values());
        }
    }

    @Override
    public List<Account> findAllActive() {
        synchronized (accounts) {
            List<Account> active = new ArrayList<>();
            for (Account account : accounts.values()) {
                if (account.isActive()) {
                    active.add(account);
                }
            }
            return active;
        }
    }

    @Override
    public List<Account> search(String query) {
        if (query == null || query.isBlank()) {
            return Collections.emptyList();
        }
        String normalizedQuery = query.trim().toLowerCase(Locale.ROOT);
        synchronized (accounts) {
            List<Account> matches = new ArrayList<>();
            for (Account account : accounts.values()) {
                boolean numberMatch = account.getAccountNumber().toLowerCase(Locale.ROOT).contains(normalizedQuery);
                boolean holderMatch = account.getAccountHolderName().toLowerCase(Locale.ROOT).contains(normalizedQuery);
                boolean typeMatch = account.getAccountType().name().toLowerCase(Locale.ROOT).contains(normalizedQuery)
                        || account.getAccountType().getDisplayName().toLowerCase(Locale.ROOT).contains(normalizedQuery);
                if (numberMatch || holderMatch || typeMatch) {
                    matches.add(account);
                }
            }
            return matches;
        }
    }

    @Override
    public boolean existsByAccountNumber(String accountNumber) {
        return findByAccountNumber(accountNumber).isPresent();
    }

    @Override
    public final void reload() {
        synchronized (accounts) {
            accounts.clear();
            loadWarnings.clear();

            if (!Files.exists(storageFile)) {
                return;
            }
            if (Files.isDirectory(storageFile)) {
                loadWarnings.add("Account storage path points to a directory instead of a file: " + storageFile);
                return;
            }

            List<String> lines;
            try {
                lines = Files.readAllLines(storageFile, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                loadWarnings.add("Unable to read account storage file (" + storageFile + "): " + ex.getMessage());
                return;
            }

            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                try {
                    Account account = deserialize(line);
                    accounts.put(account.getAccountNumber(), account);
                } catch (RuntimeException ex) {
                    loadWarnings.add("Skipped corrupted account record at line " + (i + 1) + ": " + ex.getMessage());
                }
            }
        }
    }

    private void persistAll() {
        List<String> lines = new ArrayList<>(accounts.size() + 1);
        lines.add(HEADER);
        for (Account account : accounts.values()) {
            lines.add(serialize(account));
        }
        try {
            StorageCodec.writeLinesAtomically(storageFile, lines);
        } catch (IOException ex) {
            throw new BankException("Failed to persist account records to " + storageFile + ": " + ex.getMessage(), ex);
        }
    }

    private String serialize(Account account) {
        return String.join("|",
                StorageCodec.escape(account.getAccountNumber()),
                account.getAccountType().name(),
                StorageCodec.escape(account.getAccountHolderName()),
                account.getBalance().toPlainString(),
                account.getStatus().name(),
                account.getCreatedAt().toString(),
                account.getClosedAt() == null ? "" : account.getClosedAt().toString(),
                account.getPolicyLimit().toPlainString()
        );
    }

    private Account deserialize(String line) {
        List<String> fields = StorageCodec.splitEscapedFields(line);
        if (fields.size() != EXPECTED_FIELD_COUNT) {
            throw new IllegalArgumentException("Expected " + EXPECTED_FIELD_COUNT + " fields, found " + fields.size());
        }
        String accountNumber = fields.get(0);
        AccountType type = AccountType.valueOf(fields.get(1));
        String holderName = fields.get(2);
        BigDecimal balance = new BigDecimal(fields.get(3));
        AccountStatus status = AccountStatus.valueOf(fields.get(4));
        LocalDateTime createdAt = LocalDateTime.parse(fields.get(5));
        LocalDateTime closedAt = fields.get(6).isBlank() ? null : LocalDateTime.parse(fields.get(6));
        BigDecimal policyLimit = new BigDecimal(fields.get(7));

        return switch (type) {
            case SAVINGS -> new SavingsAccount(
                    accountNumber, holderName, balance, status, createdAt, closedAt, policyLimit);
            case CURRENT -> new CurrentAccount(
                    accountNumber, holderName, balance, status, createdAt, closedAt, policyLimit);
        };
    }
}
