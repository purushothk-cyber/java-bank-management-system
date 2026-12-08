package com.bank.repository;

import com.bank.model.Transaction;

import java.util.List;

/**
 * Persistence abstraction for storing and querying transaction records.
 */
public interface TransactionRepository {

    void save(Transaction transaction);

    List<Transaction> findByAccountNumber(String accountNumber);

    List<Transaction> findAll();

    void reload();
}
