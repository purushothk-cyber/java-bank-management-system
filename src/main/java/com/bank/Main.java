package com.bank;

import com.bank.exception.BankException;
import com.bank.model.Account;
import com.bank.model.CurrentAccount;
import com.bank.model.SavingsAccount;
import com.bank.model.Transaction;
import com.bank.repository.FileAccountRepository;
import com.bank.repository.FileTransactionRepository;
import com.bank.service.Bank;
import com.bank.service.BankingService;
import com.bank.util.InputValidator;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Scanner;

/**
 * Console-based presentation layer for the Java Bank Management System.
 * Delegates all banking rules and persistence operations to {@link BankingService}.
 */
public class Main {

    private final BankingService bankingService;
    private final Scanner scanner;
    private final PrintStream out;

    public Main(BankingService bankingService, Scanner scanner, PrintStream out) {
        this.bankingService = bankingService;
        this.scanner = scanner;
        this.out = out;
    }

    public static void main(String[] args) throws java.io.IOException {
        if (args != null) {
            for (String arg : args) {
                if ("--web".equalsIgnoreCase(arg)) {
                    WebMain.main(args);
                    return;
                }
            }
        }
        FileAccountRepository accountRepository = new FileAccountRepository();
        FileTransactionRepository transactionRepository = new FileTransactionRepository();
        BankingService bank = new Bank(accountRepository, transactionRepository);

        PrintStream out = System.out;
        printLoadWarnings(accountRepository.getLoadWarnings(), out);
        printLoadWarnings(transactionRepository.getLoadWarnings(), out);

        try (Scanner scanner = new Scanner(System.in)) {
            Main app = new Main(bank, scanner, out);
            app.run();
        }
    }

    private static void printLoadWarnings(List<String> warnings, PrintStream out) {
        for (String warning : warnings) {
            out.println("[Storage Warning] " + warning);
        }
    }

    public void run() {
        boolean running = true;
        while (running) {
            printMenu();
            if (!scanner.hasNextLine()) {
                out.println();
                out.println("Input stream closed. Exiting Bank Management System.");
                break;
            }
            int choice = InputValidator.parseMenuChoice(scanner.nextLine());
            out.println();

            try {
                switch (choice) {
                    case 1 -> handleCreateAccount();
                    case 2 -> handleDeposit();
                    case 3 -> handleWithdraw();
                    case 4 -> handleTransfer();
                    case 5 -> handleCheckBalance();
                    case 6 -> handleViewAccountDetails();
                    case 7 -> handleSearchAccount();
                    case 8 -> handleViewTransactionHistory();
                    case 9 -> handleDisplayAllAccounts();
                    case 10 -> handleCloseAccount();
                    case 11 -> {
                        out.println("Thank you for using the Java Bank Management System. Goodbye!");
                        running = false;
                    }
                    default -> out.println("Invalid option. Please enter a number between 1 and 11.");
                }
            } catch (BankException | IllegalArgumentException ex) {
                out.println("Operation failed: " + ex.getMessage());
            }
            out.println();
        }
    }

    private void printMenu() {
        out.println("========================================");
        out.println("       JAVA BANK MANAGEMENT SYSTEM");
        out.println("========================================");
        out.println();
        out.println("1. Create Account");
        out.println("2. Deposit Money");
        out.println("3. Withdraw Money");
        out.println("4. Transfer Money");
        out.println("5. Check Balance");
        out.println("6. View Account Details");
        out.println("7. Search Account");
        out.println("8. View Transaction History");
        out.println("9. Display All Accounts");
        out.println("10. Close Account");
        out.println("11. Exit");
        out.println();
        out.print("Select an option: ");
    }

    private void handleCreateAccount() {
        out.println("--- Create New Bank Account ---");
        out.println("1. Savings Account (Minimum Balance: "
                + InputValidator.formatCurrency(SavingsAccount.DEFAULT_MINIMUM_BALANCE) + " default)");
        out.println("2. Current Account (Overdraft Limit: "
                + InputValidator.formatCurrency(CurrentAccount.DEFAULT_OVERDRAFT_LIMIT) + " default)");
        out.print("Select account type (1 or 2): ");

        int typeChoice = InputValidator.parseMenuChoice(readLineOrThrow());
        if (typeChoice != 1 && typeChoice != 2) {
            out.println("Invalid account type selection. Returning to main menu.");
            return;
        }

        out.print("Enter account holder name: ");
        String holderName = InputValidator.validateHolderName(readLineOrThrow());

        out.print("Enter initial deposit amount: ");
        BigDecimal initialDeposit = InputValidator.parseNonNegativeAmount(readLineOrThrow(), "Initial deposit");

        Account created;
        if (typeChoice == 1) {
            out.print("Enter minimum balance (press Enter for default "
                    + InputValidator.formatCurrency(SavingsAccount.DEFAULT_MINIMUM_BALANCE) + "): ");
            String minBalanceInput = readLineOrThrow();
            if (minBalanceInput.isBlank()) {
                created = bankingService.createSavingsAccount(holderName, initialDeposit);
            } else {
                BigDecimal minBalance = InputValidator.parseNonNegativeAmount(minBalanceInput, "Minimum balance");
                created = bankingService.createSavingsAccount(holderName, initialDeposit, minBalance);
            }
        } else {
            out.print("Enter overdraft limit (press Enter for default "
                    + InputValidator.formatCurrency(CurrentAccount.DEFAULT_OVERDRAFT_LIMIT) + "): ");
            String overdraftInput = readLineOrThrow();
            if (overdraftInput.isBlank()) {
                created = bankingService.createCurrentAccount(holderName, initialDeposit);
            } else {
                BigDecimal overdraft = InputValidator.parseNonNegativeAmount(overdraftInput, "Overdraft limit");
                created = bankingService.createCurrentAccount(holderName, initialDeposit, overdraft);
            }
        }

        out.println();
        out.println("Account created successfully!");
        out.println(created.getFormattedDetails());
    }

    private void handleDeposit() {
        out.println("--- Deposit Money ---");
        out.print("Enter account number: ");
        String accountNumber = readLineOrThrow();

        out.print("Enter deposit amount: ");
        BigDecimal amount = InputValidator.parsePositiveAmount(readLineOrThrow());

        out.print("Enter description (optional, press Enter to skip): ");
        String description = readLineOrThrow();

        Transaction tx = description.isBlank()
                ? bankingService.deposit(accountNumber, amount)
                : bankingService.deposit(accountNumber, amount, description);

        out.println("Deposit successful! Transaction ID: " + tx.getTransactionId());
        out.println("Updated Balance: " + InputValidator.formatCurrency(tx.getBalanceAfter()));
    }

    private void handleWithdraw() {
        out.println("--- Withdraw Money ---");
        out.print("Enter account number: ");
        String accountNumber = readLineOrThrow();

        out.print("Enter withdrawal amount: ");
        BigDecimal amount = InputValidator.parsePositiveAmount(readLineOrThrow());

        out.print("Enter description (optional, press Enter to skip): ");
        String description = readLineOrThrow();

        Transaction tx = description.isBlank()
                ? bankingService.withdraw(accountNumber, amount)
                : bankingService.withdraw(accountNumber, amount, description);

        out.println("Withdrawal successful! Transaction ID: " + tx.getTransactionId());
        out.println("Updated Balance: " + InputValidator.formatCurrency(tx.getBalanceAfter()));
    }

    private void handleTransfer() {
        out.println("--- Transfer Money ---");
        out.print("Enter source account number: ");
        String fromAccount = readLineOrThrow();

        out.print("Enter destination account number: ");
        String toAccount = readLineOrThrow();

        out.print("Enter transfer amount: ");
        BigDecimal amount = InputValidator.parsePositiveAmount(readLineOrThrow());

        out.print("Enter transfer note (optional, press Enter to skip): ");
        String description = readLineOrThrow();

        if (description.isBlank()) {
            bankingService.transfer(fromAccount, toAccount, amount);
        } else {
            bankingService.transfer(fromAccount, toAccount, amount, description);
        }

        BigDecimal sourceBalance = bankingService.checkBalance(fromAccount);
        out.println("Transfer completed successfully!");
        out.println("Source Account (" + fromAccount.trim().toUpperCase() + ") New Balance: "
                + InputValidator.formatCurrency(sourceBalance));
    }

    private void handleCheckBalance() {
        out.println("--- Check Account Balance ---");
        out.print("Enter account number: ");
        String accountNumber = readLineOrThrow();

        Account account = bankingService.getAccountDetails(accountNumber);
        out.println("Account Number  : " + account.getAccountNumber());
        out.println("Account Holder  : " + account.getAccountHolderName());
        out.println("Account Type    : " + account.getAccountType().getDisplayName());
        out.println("Status          : " + account.getStatus().getDisplayName());
        out.println("Current Balance : " + InputValidator.formatCurrency(account.getBalance()));
        out.println("Available Funds : " + InputValidator.formatCurrency(account.getAvailableFunds()));
    }

    private void handleViewAccountDetails() {
        out.println("--- Account Details ---");
        out.print("Enter account number: ");
        String accountNumber = readLineOrThrow();

        Account account = bankingService.getAccountDetails(accountNumber);
        out.println(account.getFormattedDetails());
    }

    private void handleSearchAccount() {
        out.println("--- Search Accounts ---");
        out.print("Enter search keyword (account number, holder name, or type): ");
        String query = readLineOrThrow();

        List<Account> matches = bankingService.searchAccounts(query);
        if (matches.isEmpty()) {
            out.println("No accounts matched \"" + query.trim() + "\".");
            return;
        }
        out.println("Found " + matches.size() + " matching account(s):");
        printAccountTable(matches);
    }

    private void handleViewTransactionHistory() {
        out.println("--- Transaction History ---");
        out.print("Enter account number: ");
        String accountNumber = readLineOrThrow();

        List<Transaction> history = bankingService.getTransactionHistory(accountNumber);
        if (history.isEmpty()) {
            out.println("No transactions found for account " + accountNumber.trim().toUpperCase() + ".");
            return;
        }

        out.println("Transactions for account " + accountNumber.trim().toUpperCase() + ":");
        out.println(String.format("%-12s | %-19s | %-14s | %12s | %12s | %-10s | %s",
                "TXN ID", "Timestamp", "Type", "Amount", "Balance", "Related", "Description"));
        out.println("-".repeat(105));
        for (Transaction tx : history) {
            out.println(tx.getFormattedSummary());
        }
    }

    private void handleDisplayAllAccounts() {
        out.println("--- All Active Bank Accounts ---");
        List<Account> activeAccounts = bankingService.getAllActiveAccounts();
        if (activeAccounts.isEmpty()) {
            out.println("No active accounts found.");
            return;
        }
        out.println("Total Active Accounts: " + activeAccounts.size());
        printAccountTable(activeAccounts);
    }

    private void handleCloseAccount() {
        out.println("--- Close Bank Account ---");
        out.print("Enter account number to close: ");
        String accountNumber = readLineOrThrow();

        Account account = bankingService.getAccountDetails(accountNumber);
        out.println("Account Holder : " + account.getAccountHolderName());
        out.println("Current Balance: " + InputValidator.formatCurrency(account.getBalance()));
        out.print("Are you sure you want to permanently close this account? (yes/no): ");
        String confirmation = readLineOrThrow().trim().toLowerCase();

        if (!confirmation.equals("yes") && !confirmation.equals("y")) {
            out.println("Account closure cancelled.");
            return;
        }

        BigDecimal disbursed = bankingService.closeAccount(accountNumber);
        out.println("Account " + account.getAccountNumber() + " has been closed.");
        out.println("Final disbursed balance: " + InputValidator.formatCurrency(disbursed));
    }

    private void printAccountTable(List<Account> accounts) {
        out.println(String.format("%-12s | %-16s | %-22s | %-8s | %14s | %14s",
                "Account No", "Type", "Holder Name", "Status", "Balance", "Available"));
        out.println("-".repeat(98));
        for (Account account : accounts) {
            out.println(String.format("%-12s | %-16s | %-22s | %-8s | %14s | %14s",
                    account.getAccountNumber(),
                    account.getAccountType().getDisplayName(),
                    truncate(account.getAccountHolderName(), 22),
                    account.getStatus().getDisplayName(),
                    InputValidator.formatCurrency(account.getBalance()),
                    InputValidator.formatCurrency(account.getAvailableFunds())));
        }
    }

    private String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 3) + "...";
    }

    private String readLineOrThrow() {
        if (!scanner.hasNextLine()) {
            throw new IllegalArgumentException("Unexpected end of input.");
        }
        return scanner.nextLine();
    }
}
