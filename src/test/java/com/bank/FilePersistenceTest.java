package com.bank;

import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.CurrentAccount;
import com.bank.model.SavingsAccount;
import com.bank.model.Transaction;
import com.bank.repository.FileAccountRepository;
import com.bank.repository.FileTransactionRepository;
import com.bank.service.Bank;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FilePersistenceTest {

    @TempDir
    Path tempDir;

    @Test
    void dataSurvivesApplicationRestartAndPreservesUniqueAccountNumberSequence() {
        Path accountsFile = tempDir.resolve("data").resolve("accounts.dat");
        Path transactionsFile = tempDir.resolve("data").resolve("transactions.dat");

        Bank firstSession = new Bank(
                new FileAccountRepository(accountsFile),
                new FileTransactionRepository(transactionsFile)
        );

        SavingsAccount savings = firstSession.createSavingsAccount(
                "Alice | Special", new BigDecimal("1200.00"), new BigDecimal("300.00"));
        CurrentAccount current = firstSession.createCurrentAccount(
                "Bob \\ Builder", new BigDecimal("400.00"), new BigDecimal("600.00"));

        firstSession.deposit(savings.getAccountNumber(), new BigDecimal("150.25"), "Bonus | Q4");
        firstSession.transfer(savings.getAccountNumber(), current.getAccountNumber(), new BigDecimal("200.00"));
        firstSession.withdraw(current.getAccountNumber(), new BigDecimal("800.00"));

        // Simulate full application restart with fresh repositories & Bank instance
        Bank restartedSession = new Bank(
                new FileAccountRepository(accountsFile),
                new FileTransactionRepository(transactionsFile)
        );

        Account restoredSavings = restartedSession.getAccountDetails(savings.getAccountNumber());
        Account restoredCurrent = restartedSession.getAccountDetails(current.getAccountNumber());

        assertInstanceOf(SavingsAccount.class, restoredSavings);
        assertInstanceOf(CurrentAccount.class, restoredCurrent);
        assertEquals("Alice | Special", restoredSavings.getAccountHolderName());
        assertEquals("Bob \\ Builder", restoredCurrent.getAccountHolderName());
        assertEquals(new BigDecimal("1150.25"), restoredSavings.getBalance());
        assertEquals(new BigDecimal("-200.00"), restoredCurrent.getBalance());
        assertEquals(new BigDecimal("300.00"), ((SavingsAccount) restoredSavings).getMinimumBalance());
        assertEquals(new BigDecimal("600.00"), ((CurrentAccount) restoredCurrent).getOverdraftLimit());

        List<Transaction> savingsHistory = restartedSession.getTransactionHistory(savings.getAccountNumber());
        assertEquals(3, savingsHistory.size());
        assertEquals("Bonus | Q4", savingsHistory.get(1).getDescription());

        // New accounts created after restart must never reuse existing account numbers
        SavingsAccount postRestart = restartedSession.createSavingsAccount("Charlie", new BigDecimal("600.00"));
        assertNotEquals(savings.getAccountNumber(), postRestart.getAccountNumber());
        assertNotEquals(current.getAccountNumber(), postRestart.getAccountNumber());
        assertEquals("ACC100003", postRestart.getAccountNumber());
    }

    @Test
    void handlesMissingAndCorruptedStorageFilesGracefully() throws Exception {
        Path accountsFile = tempDir.resolve("corrupted_accounts.dat");
        Path txFile = tempDir.resolve("corrupted_transactions.dat");

        // Missing files load cleanly without throwing
        FileAccountRepository emptyRepo = new FileAccountRepository(accountsFile);
        assertTrue(emptyRepo.findAll().isEmpty());
        assertTrue(emptyRepo.getLoadWarnings().isEmpty());

        // Mix valid and corrupted lines
        String accountsContent = String.join("\n",
                "#JAVA_BANK_ACCOUNTS_V1",
                "CORRUPTED_LINE_WITH_MISSING_FIELDS",
                "ACC100010|SAVINGS|Valid Holder|1000.00|ACTIVE|2026-01-01T10:00:00||500.00",
                "ACC100011|UNKNOWN_TYPE|Bad Type|500.00|ACTIVE|2026-01-01T10:00:00||100.00",
                "ACC100012|SAVINGS|Negative Savings|-10.00|ACTIVE|2026-01-01T10:00:00||100.00"
        );
        Files.writeString(accountsFile, accountsContent, StandardCharsets.UTF_8);

        String txContent = String.join("\n",
                "#JAVA_BANK_TRANSACTIONS_V1",
                "BAD_TX_LINE",
                "TXN-12345678|ACC100010|DEPOSIT|1000.00|1000.00||Initial deposit|2026-01-01T10:00:00"
        );
        Files.writeString(txFile, txContent, StandardCharsets.UTF_8);

        FileAccountRepository recoveredAccounts = new FileAccountRepository(accountsFile);
        FileTransactionRepository recoveredTransactions = new FileTransactionRepository(txFile);

        assertEquals(1, recoveredAccounts.findAll().size());
        assertEquals(3, recoveredAccounts.getLoadWarnings().size());
        assertEquals(AccountStatus.ACTIVE, recoveredAccounts.findByAccountNumber("ACC100010").orElseThrow().getStatus());

        assertEquals(1, recoveredTransactions.findAll().size());
        assertEquals(1, recoveredTransactions.getLoadWarnings().size());
    }
}
