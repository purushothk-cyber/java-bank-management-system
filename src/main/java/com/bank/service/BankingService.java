package com.bank.service;

import com.bank.model.Account;
import com.bank.model.AccountType;
import com.bank.model.CurrentAccount;
import com.bank.model.SavingsAccount;
import com.bank.model.Transaction;

import java.math.BigDecimal;
import java.util.List;

/**
 * Core banking operations contract separating business logic from presentation and storage details.
 */
public interface BankingService {

    SavingsAccount createSavingsAccount(String holderName, BigDecimal initialDeposit);

    SavingsAccount createSavingsAccount(String holderName, BigDecimal initialDeposit, BigDecimal minimumBalance);

    CurrentAccount createCurrentAccount(String holderName, BigDecimal initialDeposit);

    CurrentAccount createCurrentAccount(String holderName, BigDecimal initialDeposit, BigDecimal overdraftLimit);

    Transaction deposit(String accountNumber, BigDecimal amount);

    Transaction deposit(String accountNumber, BigDecimal amount, String description);

    Transaction withdraw(String accountNumber, BigDecimal amount);

    Transaction withdraw(String accountNumber, BigDecimal amount, String description);

    void transfer(String fromAccountNumber, String toAccountNumber, BigDecimal amount);

    void transfer(String fromAccountNumber, String toAccountNumber, BigDecimal amount, String description);

    BigDecimal checkBalance(String accountNumber);

    Account getAccountDetails(String accountNumber);

    List<Account> searchAccounts(String query);

    List<Account> searchAccounts(AccountType accountType);

    List<Transaction> getTransactionHistory(String accountNumber);

    List<Account> getAllActiveAccounts();

    List<Account> getAllAccounts();

    BigDecimal closeAccount(String accountNumber);
}
