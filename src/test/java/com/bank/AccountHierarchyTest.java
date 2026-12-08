package com.bank;

import com.bank.exception.AccountClosedException;
import com.bank.exception.InsufficientFundsException;
import com.bank.exception.InvalidAmountException;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AccountType;
import com.bank.model.CurrentAccount;
import com.bank.model.SavingsAccount;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class AccountHierarchyTest {

    @Test
    void savingsAccountEnforcesMinimumBalanceAndNoNegativeBalance() {
        Account savings = new SavingsAccount("ACC100001", "Alice Johnson", new BigDecimal("1000.00"));
        assertEquals(AccountType.SAVINGS, savings.getAccountType());
        assertEquals(new BigDecimal("500.00"), savings.getAvailableFunds());

        savings.withdraw(new BigDecimal("500.00"));
        assertEquals(new BigDecimal("500.00"), savings.getBalance());

        assertThrows(InsufficientFundsException.class, () -> savings.withdraw(new BigDecimal("0.01")));
        assertEquals(new BigDecimal("500.00"), savings.getBalance());
    }

    @Test
    void savingsAccountSupportsConfigurableMinimumBalance() {
        SavingsAccount savings = new SavingsAccount(
                "ACC100002", "Bob Smith", new BigDecimal("300.00"), new BigDecimal("100.00"));

        assertEquals(new BigDecimal("100.00"), savings.getMinimumBalance());
        assertEquals(new BigDecimal("200.00"), savings.getAvailableFunds());

        savings.withdraw(new BigDecimal("200.00"));
        assertEquals(new BigDecimal("100.00"), savings.getBalance());

        assertThrows(InsufficientFundsException.class, () -> savings.withdraw(new BigDecimal("1.00")));
    }

    @Test
    void savingsAccountRejectsInitialDepositBelowMinimumBalance() {
        assertThrows(InsufficientFundsException.class, () ->
                new SavingsAccount("ACC100003", "Carol", new BigDecimal("200.00"), new BigDecimal("500.00")));
    }

    @Test
    void currentAccountAllowsOverdraftWithinLimitAndRejectsExcess() {
        Account current = new CurrentAccount(
                "ACC100004", "David Lee", new BigDecimal("250.00"), new BigDecimal("500.00"));
        assertEquals(AccountType.CURRENT, current.getAccountType());
        assertEquals(new BigDecimal("750.00"), current.getAvailableFunds());

        current.withdraw(new BigDecimal("750.00"));
        assertEquals(new BigDecimal("-500.00"), current.getBalance());
        assertEquals(new BigDecimal("0.00"), current.getAvailableFunds());

        assertThrows(InsufficientFundsException.class, () -> current.withdraw(new BigDecimal("0.01")));
        assertEquals(new BigDecimal("-500.00"), current.getBalance());
    }

    @Test
    void closedAccountCannotDepositWithdrawOrCloseAgain() {
        Account savings = new SavingsAccount("ACC100005", "Eva Green", new BigDecimal("800.00"));
        BigDecimal payout = savings.close();

        assertEquals(new BigDecimal("800.00"), payout);
        assertEquals(AccountStatus.CLOSED, savings.getStatus());
        assertFalse(savings.isActive());
        assertEquals(new BigDecimal("0.00"), savings.getBalance());

        assertThrows(AccountClosedException.class, () -> savings.deposit(new BigDecimal("50.00")));
        assertThrows(AccountClosedException.class, () -> savings.withdraw(new BigDecimal("10.00")));
        assertThrows(AccountClosedException.class, savings::close);
    }

    @Test
    void overdrawnCurrentAccountCannotBeClosedUntilSettled() {
        CurrentAccount current = new CurrentAccount(
                "ACC100006", "Frank White", new BigDecimal("100.00"), new BigDecimal("300.00"));
        current.withdraw(new BigDecimal("250.00"));
        assertEquals(new BigDecimal("-150.00"), current.getBalance());

        assertThrows(InsufficientFundsException.class, current::close);
        assertTrue(current.isActive());

        current.deposit(new BigDecimal("200.00"));
        assertEquals(new BigDecimal("50.00"), current.getBalance());
        assertEquals(new BigDecimal("50.00"), current.close());
        assertEquals(AccountStatus.CLOSED, current.getStatus());
    }

    @Test
    void depositAndWithdrawalRejectNonPositiveAmounts() {
        Account account = new CurrentAccount("ACC100007", "Grace Hopper", new BigDecimal("100.00"));
        assertThrows(InvalidAmountException.class, () -> account.deposit(BigDecimal.ZERO));
        assertThrows(InvalidAmountException.class, () -> account.deposit(new BigDecimal("-25.00")));
        assertThrows(InvalidAmountException.class, () -> account.withdraw(BigDecimal.ZERO));
        assertThrows(InvalidAmountException.class, () -> account.withdraw(new BigDecimal("-10.00")));
        assertThrows(InvalidAmountException.class, () -> account.deposit(null));
    }
}
