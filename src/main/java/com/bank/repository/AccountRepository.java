package com.bank.repository;

import com.bank.model.Account;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Persistence abstraction for managing bank accounts.
 */
public interface AccountRepository {

    void save(Account account);

    void saveAll(Collection<Account> accounts);

    Optional<Account> findByAccountNumber(String accountNumber);

    List<Account> findAll();

    List<Account> findAllActive();

    List<Account> search(String query);

    boolean existsByAccountNumber(String accountNumber);

    void reload();
}
