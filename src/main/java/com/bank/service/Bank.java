package com.bank.service;

import com.bank.exception.AccountNotFoundException;
import com.bank.exception.InvalidTransactionException;
import com.bank.model.Account;
import com.bank.model.AccountType;
import com.bank.model.CurrentAccount;
import com.bank.model.SavingsAccount;
import com.bank.model.Transaction;
import com.bank.model.TransactionType;
import com.bank.repository.AccountRepository;
import com.bank.repository.FileAccountRepository;
import com.bank.repository.FileTransactionRepository;
import com.bank.repository.TransactionRepository;
import com.bank.util.AccountNumberGenerator;
import com.bank.util.InputValidator;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Primary banking service implementation coordinating domain models, repositories, and transaction logging.
 * Demonstrates composition, constructor overloading, method overloading, and polymorphic account handling.
 */
public class Bank implements BankingService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final AccountNumberGenerator accountNumberGenerator;

    /**
     * Creates a Bank instance backed by default file repositories in the {@code data/} directory.
     */
    public Bank() {
        this(new FileAccountRepository(), new FileTransactionRepository());
    }

    /**
     * Overloaded constructor accepting custom repositories (useful for custom paths or testing).
     */
    public Bank(AccountRepository accountRepository, TransactionRepository transactionRepository) {
        this(accountRepository, transactionRepository, new AccountNumberGenerator());
    }

    /**
     * Overloaded constructor allowing full dependency injection of repositories and generator.
     */
    public Bank(AccountRepository accountRepository,
                TransactionRepository transactionRepository,
                AccountNumberGenerator accountNumberGenerator) {
        this.accountRepository = Objects.requireNonNull(accountRepository, "AccountRepository cannot be null.");
        this.transactionRepository = Objects.requireNonNull(transactionRepository, "TransactionRepository cannot be null.");
        this.accountNumberGenerator = Objects.requireNonNull(accountNumberGenerator, "AccountNumberGenerator cannot be null.");
        syncGeneratorWithPersistedAccounts();
    }

    private void syncGeneratorWithPersistedAccounts() {
        List<Account> existingAccounts = accountRepository.findAll();
        List<String> existingNumbers = new ArrayList<>(existingAccounts.size());
        for (Account account : existingAccounts) {
            existingNumbers.add(account.getAccountNumber());
        }
        accountNumberGenerator.syncWithExistingAccountNumbers(existingNumbers);
    }

    @Override
    public SavingsAccount createSavingsAccount(String holderName, BigDecimal initialDeposit) {
        return createSavingsAccount(holderName, initialDeposit, SavingsAccount.DEFAULT_MINIMUM_BALANCE);
    }

    @Override
    public synchronized SavingsAccount createSavingsAccount(String holderName,
                                                            BigDecimal initialDeposit,
                                                            BigDecimal minimumBalance) {
        String accountNumber = generateUniqueAccountNumber();
        SavingsAccount account = new SavingsAccount(accountNumber, holderName, initialDeposit, minimumBalance);
        registerNewAccount(account);
        return account;
    }

    @Override
    public CurrentAccount createCurrentAccount(String holderName, BigDecimal initialDeposit) {
        return createCurrentAccount(holderName, initialDeposit, CurrentAccount.DEFAULT_OVERDRAFT_LIMIT);
    }

    @Override
    public synchronized CurrentAccount createCurrentAccount(String holderName,
                                                            BigDecimal initialDeposit,
                                                            BigDecimal overdraftLimit) {
        String accountNumber = generateUniqueAccountNumber();
        CurrentAccount account = new CurrentAccount(accountNumber, holderName, initialDeposit, overdraftLimit);
        registerNewAccount(account);
        return account;
    }

    private String generateUniqueAccountNumber() {
        String candidate = accountNumberGenerator.generate();
        while (accountRepository.existsByAccountNumber(candidate)) {
            candidate = accountNumberGenerator.generate();
        }
        return candidate;
    }

    private void registerNewAccount(Account account) {
        if (accountRepository.existsByAccountNumber(account.getAccountNumber())) {
            throw new InvalidTransactionException("Duplicate account number detected: " + account.getAccountNumber());
        }
        accountRepository.save(account);
        Transaction openingTx = new Transaction(
                account.getAccountNumber(),
                TransactionType.ACCOUNT_OPENED,
                account.getBalance(),
                account.getBalance(),
                account.getAccountType().getDisplayName() + " opened"
        );
        transactionRepository.save(openingTx);
    }

    @Override
    public Transaction deposit(String accountNumber, BigDecimal amount) {
        return deposit(accountNumber, amount, "Cash deposit");
    }

    @Override
    public synchronized Transaction deposit(String accountNumber, BigDecimal amount, String description) {
        Account account = getAccountDetails(accountNumber);
        BigDecimal validatedAmount = InputValidator.validatePositiveAmount(amount);
        BigDecimal updatedBalance = account.deposit(validatedAmount, description);
        accountRepository.save(account);

        String note = (description == null || description.isBlank()) ? "Cash deposit" : description.trim();
        Transaction tx = new Transaction(
                account.getAccountNumber(),
                TransactionType.DEPOSIT,
                validatedAmount,
                updatedBalance,
                note
        );
        transactionRepository.save(tx);
        return tx;
    }

    @Override
    public Transaction withdraw(String accountNumber, BigDecimal amount) {
        return withdraw(accountNumber, amount, "Cash withdrawal");
    }

    @Override
    public synchronized Transaction withdraw(String accountNumber, BigDecimal amount, String description) {
        Account account = getAccountDetails(accountNumber);
        BigDecimal validatedAmount = InputValidator.validatePositiveAmount(amount);
        BigDecimal updatedBalance = account.withdraw(validatedAmount, description);
        accountRepository.save(account);

        String note = (description == null || description.isBlank()) ? "Cash withdrawal" : description.trim();
        Transaction tx = new Transaction(
                account.getAccountNumber(),
                TransactionType.WITHDRAWAL,
                validatedAmount,
                updatedBalance,
                note
        );
        transactionRepository.save(tx);
        return tx;
    }

    @Override
    public void transfer(String fromAccountNumber, String toAccountNumber, BigDecimal amount) {
        transfer(fromAccountNumber, toAccountNumber, amount, "Account transfer");
    }

    @Override
    public synchronized void transfer(String fromAccountNumber,
                                      String toAccountNumber,
                                      BigDecimal amount,
                                      String description) {
        String normalizedFrom = InputValidator.validateAccountNumber(fromAccountNumber);
        String normalizedTo = InputValidator.validateAccountNumber(toAccountNumber);

        if (normalizedFrom.equals(normalizedTo)) {
            throw new InvalidTransactionException("Cannot transfer money to the same account (" + normalizedFrom + ").");
        }

        BigDecimal validatedAmount = InputValidator.validatePositiveAmount(amount);
        Account source = getAccountDetails(normalizedFrom);
        Account target = getAccountDetails(normalizedTo);

        // Validate both accounts are active before modifying any balance.
        source.ensureActive();
        target.ensureActive();

        String note = (description == null || description.isBlank()) ? "Account transfer" : description.trim();

        // Polymorphic withdrawal validation executes on source before mutating target.
        BigDecimal sourceBalanceAfter = source.withdraw(validatedAmount, note);
        BigDecimal targetBalanceAfter;
        try {
            targetBalanceAfter = target.deposit(validatedAmount, note);
            accountRepository.saveAll(List.of(source, target));
        } catch (RuntimeException ex) {
            // Roll back source debit to guarantee failed transfers never alter balances.
            source.deposit(validatedAmount, "Transfer rollback");
            throw ex;
        }

        Transaction debitTx = new Transaction(
                source.getAccountNumber(),
                TransactionType.TRANSFER_OUT,
                validatedAmount,
                sourceBalanceAfter,
                target.getAccountNumber(),
                note + " -> " + target.getAccountNumber()
        );
        Transaction creditTx = new Transaction(
                target.getAccountNumber(),
                TransactionType.TRANSFER_IN,
                validatedAmount,
                targetBalanceAfter,
                source.getAccountNumber(),
                note + " <- " + source.getAccountNumber()
        );
        transactionRepository.save(debitTx);
        transactionRepository.save(creditTx);
    }

    @Override
    public BigDecimal checkBalance(String accountNumber) {
        return getAccountDetails(accountNumber).getBalance();
    }

    @Override
    public Account getAccountDetails(String accountNumber) {
        String normalized = InputValidator.validateAccountNumber(accountNumber);
        return accountRepository.findByAccountNumber(normalized)
                .orElseThrow(() -> new AccountNotFoundException(normalized, true));
    }

    @Override
    public List<Account> searchAccounts(String query) {
        return accountRepository.search(query);
    }

    @Override
    public List<Account> searchAccounts(AccountType accountType) {
        if (accountType == null) {
            return List.of();
        }
        List<Account> matches = new ArrayList<>();
        for (Account account : accountRepository.findAll()) {
            if (account.getAccountType() == accountType) {
                matches.add(account);
            }
        }
        return matches;
    }

    @Override
    public List<Transaction> getTransactionHistory(String accountNumber) {
        Account account = getAccountDetails(accountNumber);
        return transactionRepository.findByAccountNumber(account.getAccountNumber());
    }

    @Override
    public List<Account> getAllActiveAccounts() {
        return accountRepository.findAllActive();
    }

    @Override
    public List<Account> getAllAccounts() {
        return accountRepository.findAll();
    }

    @Override
    public synchronized BigDecimal closeAccount(String accountNumber) {
        Account account = getAccountDetails(accountNumber);
        BigDecimal finalPayout = account.close();
        accountRepository.save(account);

        Transaction closeTx = new Transaction(
                account.getAccountNumber(),
                TransactionType.ACCOUNT_CLOSED,
                finalPayout,
                account.getBalance(),
                "Account closed; final disbursement: " + InputValidator.formatCurrency(finalPayout)
        );
        transactionRepository.save(closeTx);
        return finalPayout;
    }
}
