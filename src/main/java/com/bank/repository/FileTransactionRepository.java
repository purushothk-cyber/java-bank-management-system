package com.bank.repository;

import com.bank.exception.BankException;
import com.bank.model.Transaction;
import com.bank.model.TransactionType;
import com.bank.util.InputValidator;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Structured file-based implementation of {@link TransactionRepository}.
 * Stores transaction records in a pipe-delimited UTF-8 file and handles missing or corrupted entries gracefully.
 */
public class FileTransactionRepository implements TransactionRepository {

    public static final Path DEFAULT_STORAGE_PATH = Paths.get("data", "transactions.dat");
    private static final String HEADER = "#JAVA_BANK_TRANSACTIONS_V1";
    private static final int EXPECTED_FIELD_COUNT = 8;

    private final Path storageFile;
    private final List<Transaction> transactions = new ArrayList<>();
    private final List<String> loadWarnings = new ArrayList<>();

    public FileTransactionRepository() {
        this(DEFAULT_STORAGE_PATH);
    }

    public FileTransactionRepository(Path storageFile) {
        this.storageFile = storageFile;
        reload();
    }

    public Path getStorageFile() {
        return storageFile;
    }

    public List<String> getLoadWarnings() {
        synchronized (transactions) {
            return Collections.unmodifiableList(new ArrayList<>(loadWarnings));
        }
    }

    @Override
    public void save(Transaction transaction) {
        if (transaction == null) {
            throw new IllegalArgumentException("Transaction cannot be null.");
        }
        synchronized (transactions) {
            transactions.add(transaction);
            persistAll();
        }
    }

    @Override
    public List<Transaction> findByAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.isBlank()) {
            return Collections.emptyList();
        }
        String normalized = InputValidator.validateAccountNumber(accountNumber);
        synchronized (transactions) {
            List<Transaction> result = new ArrayList<>();
            for (Transaction tx : transactions) {
                if (tx.getAccountNumber().equals(normalized)) {
                    result.add(tx);
                }
            }
            return result;
        }
    }

    @Override
    public List<Transaction> findAll() {
        synchronized (transactions) {
            return new ArrayList<>(transactions);
        }
    }

    @Override
    public final void reload() {
        synchronized (transactions) {
            transactions.clear();
            loadWarnings.clear();

            if (!Files.exists(storageFile)) {
                return;
            }
            if (Files.isDirectory(storageFile)) {
                loadWarnings.add("Transaction storage path points to a directory instead of a file: " + storageFile);
                return;
            }

            List<String> lines;
            try {
                lines = Files.readAllLines(storageFile, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                loadWarnings.add("Unable to read transaction storage file (" + storageFile + "): " + ex.getMessage());
                return;
            }

            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                try {
                    transactions.add(deserialize(line));
                } catch (RuntimeException ex) {
                    loadWarnings.add("Skipped corrupted transaction record at line " + (i + 1) + ": " + ex.getMessage());
                }
            }
        }
    }

    private void persistAll() {
        List<String> lines = new ArrayList<>(transactions.size() + 1);
        lines.add(HEADER);
        for (Transaction tx : transactions) {
            lines.add(serialize(tx));
        }
        try {
            StorageCodec.writeLinesAtomically(storageFile, lines);
        } catch (IOException ex) {
            throw new BankException("Failed to persist transaction records to " + storageFile + ": " + ex.getMessage(), ex);
        }
    }

    private String serialize(Transaction tx) {
        return String.join("|",
                StorageCodec.escape(tx.getTransactionId()),
                StorageCodec.escape(tx.getAccountNumber()),
                tx.getType().name(),
                tx.getAmount().toPlainString(),
                tx.getBalanceAfter().toPlainString(),
                StorageCodec.escape(tx.getRelatedAccountNumber()),
                StorageCodec.escape(tx.getDescription()),
                tx.getTimestamp().toString()
        );
    }

    private Transaction deserialize(String line) {
        List<String> fields = StorageCodec.splitEscapedFields(line);
        if (fields.size() != EXPECTED_FIELD_COUNT) {
            throw new IllegalArgumentException("Expected " + EXPECTED_FIELD_COUNT + " fields, found " + fields.size());
        }
        String transactionId = fields.get(0);
        String accountNumber = fields.get(1);
        TransactionType type = TransactionType.valueOf(fields.get(2));
        BigDecimal amount = new BigDecimal(fields.get(3));
        BigDecimal balanceAfter = new BigDecimal(fields.get(4));
        String relatedAccountNumber = fields.get(5).isBlank() ? null : fields.get(5);
        String description = fields.get(6);
        LocalDateTime timestamp = LocalDateTime.parse(fields.get(7));

        return new Transaction(
                transactionId,
                accountNumber,
                type,
                amount,
                balanceAfter,
                relatedAccountNumber,
                description,
                timestamp
        );
    }
}
