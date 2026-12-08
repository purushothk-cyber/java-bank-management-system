package com.bank;

import com.bank.exception.AccountClosedException;
import com.bank.exception.AccountNotFoundException;
import com.bank.exception.InsufficientFundsException;
import com.bank.exception.InvalidAmountException;
import com.bank.exception.InvalidTransactionException;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.model.CurrentAccount;
import com.bank.model.SavingsAccount;
import com.bank.model.Transaction;
import com.bank.model.TransactionType;
import com.bank.repository.FileAccountRepository;
import com.bank.repository.FileTransactionRepository;
import com.bank.service.Bank;
import com.bank.service.BankingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BankServiceTest {

    @TempDir
    Path tempDir;

    private BankingService bank;

    @BeforeEach
    void setUp() {
        FileAccountRepository accountRepo = new FileAccountRepository(tempDir.resolve("accounts.dat"));
        FileTransactionRepository txRepo = new FileTransactionRepository(tempDir.resolve("transactions.dat"));
        bank = new Bank(accountRepo, txRepo);
    }

    @Test
    void createAccountsGeneratesUniqueNumbersAndActiveStatus() {
        SavingsAccount s1 = bank.createSavingsAccount("Alice", new BigDecimal("1000.00"));
        CurrentAccount c1 = bank.createCurrentAccount("Bob", new BigDecimal("500.00"));
        SavingsAccount s2 = bank.createSavingsAccount("Charlie", new BigDecimal("250.00"), new BigDecimal("100.00"));

        assertNotEquals(s1.getAccountNumber(), c1.getAccountNumber());
        assertNotEquals(c1.getAccountNumber(), s2.getAccountNumber());
        assertEquals(AccountStatus.ACTIVE, s1.getStatus());
        assertEquals(3, bank.getAllActiveAccounts().size());
    }

    @Test
    void depositAndWithdrawUpdateBalanceAndRecordTransactions() {
        SavingsAccount savings = bank.createSavingsAccount("Alice", new BigDecimal("1000.00"));
        bank.deposit(savings.getAccountNumber(), new BigDecimal("250.50"), "Salary credit");
        bank.withdraw(savings.getAccountNumber(), new BigDecimal("150.25"), "ATM withdrawal");

        assertEquals(new BigDecimal("1100.25"), bank.checkBalance(savings.getAccountNumber()));

        List<Transaction> history = bank.getTransactionHistory(savings.getAccountNumber());
        assertEquals(3, history.size());
        assertEquals(TransactionType.ACCOUNT_OPENED, history.get(0).getType());
        assertEquals(TransactionType.DEPOSIT, history.get(1).getType());
        assertEquals(TransactionType.WITHDRAWAL, history.get(2).getType());
        assertEquals(new BigDecimal("1100.25"), history.get(2).getBalanceAfter());
    }

    @Test
    void successfulTransferUpdatesBothAccountsAndCreatesPairedTransactions() {
        SavingsAccount from = bank.createSavingsAccount("Alice", new BigDecimal("1500.00"), new BigDecimal("200.00"));
        CurrentAccount to = bank.createCurrentAccount("Bob", new BigDecimal("300.00"), new BigDecimal("500.00"));

        bank.transfer(from.getAccountNumber(), to.getAccountNumber(), new BigDecimal("400.00"), "Rent payment");

        assertEquals(new BigDecimal("1100.00"), bank.checkBalance(from.getAccountNumber()));
        assertEquals(new BigDecimal("700.00"), bank.checkBalance(to.getAccountNumber()));

        List<Transaction> fromTx = bank.getTransactionHistory(from.getAccountNumber());
        List<Transaction> toTx = bank.getTransactionHistory(to.getAccountNumber());
        assertEquals(TransactionType.TRANSFER_OUT, fromTx.get(fromTx.size() - 1).getType());
        assertEquals(to.getAccountNumber(), fromTx.get(fromTx.size() - 1).getRelatedAccountNumber());
        assertEquals(TransactionType.TRANSFER_IN, toTx.get(toTx.size() - 1).getType());
        assertEquals(from.getAccountNumber(), toTx.get(toTx.size() - 1).getRelatedAccountNumber());
    }

    @Test
    void failedTransfersDoNotAlterAnyBalances() {
        SavingsAccount from = bank.createSavingsAccount("Alice", new BigDecimal("700.00"), new BigDecimal("500.00"));
        CurrentAccount to = bank.createCurrentAccount("Bob", new BigDecimal("400.00"));
        SavingsAccount closedTarget = bank.createSavingsAccount("Closed User", new BigDecimal("600.00"));
        bank.closeAccount(closedTarget.getAccountNumber());

        // Violates minimum balance
        assertThrows(InsufficientFundsException.class, () ->
                bank.transfer(from.getAccountNumber(), to.getAccountNumber(), new BigDecimal("300.00")));

        // Same account transfer
        assertThrows(InvalidTransactionException.class, () ->
                bank.transfer(from.getAccountNumber(), from.getAccountNumber(), new BigDecimal("50.00")));

        // Transfer to closed account
        assertThrows(AccountClosedException.class, () ->
                bank.transfer(from.getAccountNumber(), closedTarget.getAccountNumber(), new BigDecimal("100.00")));

        // Transfer to nonexistent account
        assertThrows(AccountNotFoundException.class, () ->
                bank.transfer(from.getAccountNumber(), "ACC999999", new BigDecimal("100.00")));

        // Invalid negative transfer amount
        assertThrows(InvalidAmountException.class, () ->
                bank.transfer(from.getAccountNumber(), to.getAccountNumber(), new BigDecimal("-50.00")));

        assertEquals(new BigDecimal("700.00"), bank.checkBalance(from.getAccountNumber()));
        assertEquals(new BigDecimal("400.00"), bank.checkBalance(to.getAccountNumber()));
    }

    @Test
    void searchAndDisplayActiveAccountsExcludeClosedFromActiveList() {
        SavingsAccount s1 = bank.createSavingsAccount("Alice Wonder", new BigDecimal("1000.00"));
        CurrentAccount c1 = bank.createCurrentAccount("Bob Builder", new BigDecimal("500.00"));
        bank.closeAccount(c1.getAccountNumber());

        List<Account> active = bank.getAllActiveAccounts();
        assertEquals(1, active.size());
        assertEquals(s1.getAccountNumber(), active.get(0).getAccountNumber());

        assertEquals(1, bank.searchAccounts("wonder").size());
        assertEquals(1, bank.searchAccounts(AccountType.SAVINGS).size());
        assertEquals(1, bank.searchAccounts(AccountType.CURRENT).size());
        assertEquals(2, bank.getAllAccounts().size());
    }

    @Test
    void closedAccountRestrictionsPreventSubsequentTransactions() {
        SavingsAccount account = bank.createSavingsAccount("Alice", new BigDecimal("900.00"));
        CurrentAccount other = bank.createCurrentAccount("Bob", new BigDecimal("200.00"));

        BigDecimal payout = bank.closeAccount(account.getAccountNumber());
        assertEquals(new BigDecimal("900.00"), payout);

        assertThrows(AccountClosedException.class, () ->
                bank.deposit(account.getAccountNumber(), new BigDecimal("100.00")));
        assertThrows(AccountClosedException.class, () ->
                bank.withdraw(account.getAccountNumber(), new BigDecimal("50.00")));
        assertThrows(AccountClosedException.class, () ->
                bank.transfer(account.getAccountNumber(), other.getAccountNumber(), new BigDecimal("10.00")));
        assertThrows(AccountClosedException.class, () ->
                bank.closeAccount(account.getAccountNumber()));
    }
}
