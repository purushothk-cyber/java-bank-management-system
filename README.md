# Java Bank Management System

An educational, console-based Bank Management System built from scratch with **Core Java 17+**, **Object-Oriented Programming (OOP)**, **BigDecimal** monetary precision, **structured file persistence**, and **JUnit 5** automated tests.

> **Disclaimer:** This is an educational banking simulation designed to demonstrate OOP architecture, financial precision with `BigDecimal`, exception handling, and file persistence. It is **not** a production banking system and does not implement production-grade security, authentication, encryption, or regulatory compliance.

---

## Features

1. **Create Savings Account** with configurable minimum balance (default `$500.00`).
2. **Create Current Account** with configurable overdraft limit (default `$1,000.00`).
3. **Unique Account Number Generation** (`ACC100001`, `ACC100002`, ...) persisted across restarts.
4. **Deposit Money** with positive amount validation and optional transaction notes.
5. **Withdraw Money** enforcing polymorphic account rules (minimum balance vs. overdraft limit).
6. **Transfer Money** between accounts with atomic failure protection (failed transfers never mutate balances).
7. **Check Account Balance** showing both current balance and withdrawable/available funds.
8. **View Complete Account Details** including policy limits, status, and timestamps.
9. **Search Accounts** by account number, holder name, or account type.
10. **View Transaction History** with transaction IDs, timestamps, types, amounts, running balances, and related accounts.
11. **Close Bank Accounts** (prevents closing overdrawn accounts, disburses remaining balance, and blocks subsequent transactions).
12. **Display All Active Accounts** in a formatted summary table.
13. **Permanent Data Persistence** in a dedicated `data/` directory after every successful operation.
14. **Restart Recovery** restoring accounts, transaction ledgers, and sequence numbering automatically.
15. **Transaction Record Keeping** for openings, deposits, withdrawals, transfers, and closures.

---

## Technology Stack

- **Java 17+** (Core Java, Collections Framework, `java.time`, `java.nio.file`)
- **BigDecimal** (`java.math.BigDecimal`) for exact monetary calculations
- **Maven** for build and dependency management
- **JUnit 5** (`junit-jupiter`) for automated unit and persistence testing
- No Spring Boot or external runtime frameworks

---

## OOP Concepts Demonstrated

- **Encapsulation:** `Account` keeps `accountNumber`, `accountHolderName`, `balance`, `status`, `createdAt`, and `closedAt` `private`. There is no public `setBalance(...)` method; balances change only through validated operations (`deposit`, `withdraw`, `close`).
- **Inheritance:** `SavingsAccount` and `CurrentAccount` extend the abstract `Account` base class.
- **Abstraction:** `Account` defines abstract methods (`getAccountType()`, `validateWithdrawal(BigDecimal)`, `getAvailableFunds()`, `getPolicyLimit()`, `getAccountSpecificSummary()`) implemented by subclasses.
- **Polymorphism:** `Bank`, `BankingService`, and repositories hold `Account` references and invoke account-specific withdrawal validation and available-funds calculations polymorphically at runtime.
- **Composition:** `Bank` composes `AccountRepository`, `TransactionRepository`, and `AccountNumberGenerator`.
- **Method Overloading:** Overloaded `deposit(...)`, `withdraw(...)`, `transfer(...)`, `createSavingsAccount(...)`, `createCurrentAccount(...)`, and `searchAccounts(...)` methods.
- **Constructor Overloading:** `Account`, `SavingsAccount`, `CurrentAccount`, `Transaction`, and `Bank` provide overloaded constructors for creation, configuration, dependency injection, and persistence restoration.
- **Interfaces:** `BankingService`, `AccountRepository`, and `TransactionRepository` decouple contracts from implementations.

---

## Project Architecture & Folder Structure

The project follows a layered architecture separating **Presentation** (`Main`), **Business Logic** (`service`), **Domain Models** (`model`), **Persistence** (`repository`), **Domain Exceptions** (`exception`), and **Validation/Utilities** (`util`):

```text
Bank System/
├── pom.xml
├── README.md
├── start-web.bat                            # One-click Windows launcher for the Web UI
├── .gitignore
├── data/                                    # Created at runtime for persistent storage
│   ├── accounts.dat
│   └── transactions.dat
└── src/
    ├── main/
    │   ├── java/com/bank/
    │   │   ├── Main.java                    # Console menu & --web launcher
    │   │   ├── WebMain.java                 # Embedded web server entry point
    │   │   ├── exception/
    │   │   │   ├── BankException.java
    │   │   │   ├── AccountNotFoundException.java
    │   │   │   ├── InsufficientFundsException.java
    │   │   │   ├── InvalidAmountException.java
    │   │   │   ├── AccountClosedException.java
    │   │   │   └── InvalidTransactionException.java
    │   │   ├── model/
    │   │   │   ├── Account.java             # Abstract base account
    │   │   │   ├── SavingsAccount.java      # Minimum balance rules
    │   │   │   ├── CurrentAccount.java      # Overdraft limit rules
    │   │   │   ├── Transaction.java         # Immutable ledger entry
    │   │   │   ├── AccountStatus.java
    │   │   │   ├── AccountType.java
    │   │   │   └── TransactionType.java
    │   │   ├── repository/
    │   │   │   ├── AccountRepository.java
    │   │   │   ├── FileAccountRepository.java   # Escaped pipe-delimited atomic storage
    │   │   │   ├── StorageCodec.java            # Shared escaping & atomic write helper
    │   │   │   ├── TransactionRepository.java
    │   │   │   └── FileTransactionRepository.java
    │   │   ├── service/
    │   │   │   ├── BankingService.java      # Service contract
    │   │   │   └── Bank.java                # Core banking & transfer logic
    │   │   ├── util/
    │   │   │   ├── InputValidator.java      # Monetary & input validation
    │   │   │   └── AccountNumberGenerator.java  # Sequence-preserving ID generator
    │   │   └── web/
    │   │       ├── BankWebServer.java       # Embedded JDK HttpServer & REST API
    │   │       └── JsonCodec.java           # Zero-dependency JSON serialization
    │   └── resources/web/
    │       ├── index.html                   # Browser dashboard UI
    │       ├── styles.css
    │       └── app.js
    └── test/java/com/bank/
        ├── AccountHierarchyTest.java
        ├── BankServiceTest.java
        ├── BankWebServerTest.java
        ├── FilePersistenceTest.java
        └── InputValidatorTest.java
```

---

## Prerequisites

- **Java Development Kit (JDK) 17 or higher** (`java` and `javac`)
- **Apache Maven 3.8+** (`mvn`)

---

## How to Compile and Run

### Web Interface (Browser Dashboard)

Launch the zero-dependency embedded Java HTTP server (uses `com.sun.net.httpserver.HttpServer`, default `http://localhost:8080`):

```powershell
# Quick Windows launcher (starts server and opens browser)
.\start-web.bat
```

Or run directly with Java:

```powershell
java -jar target\java-bank-management-system-1.0.0.jar --web
# Custom port:
java -jar target\java-bank-management-system-1.0.0.jar --web --port=9090
```

### Console Interface (Maven)

```bash
# Compile the project
mvn compile

# Run the console application
mvn exec:java
```

Or package and run the executable JAR:

```bash
mvn package
java -jar target/java-bank-management-system-1.0.0.jar
```

### Without Maven (Direct `javac` / `java`)

```powershell
$files = Get-ChildItem -Path src\main\java -Filter *.java -Recurse | ForEach-Object { $_.FullName }
javac --release 17 -d target\classes $files
Copy-Item -Recurse -Force src\main\resources\* target\classes\
java -cp target\classes com.bank.Main
```

---

## How to Run Tests

```bash
mvn test
```

The JUnit 5 suite verifies:
- Savings and Current account creation and unique account numbering
- Deposits, withdrawals, and scale/amount validation
- Savings minimum balance and non-negative balance rules
- Current account overdraft limits and overdrawn closure prevention
- Successful transfers and atomic failed-transfer rollback
- Closed account restrictions
- Persistence across restarts and graceful handling of missing/corrupted storage files

---

## Example Application Output

```text
========================================
       JAVA BANK MANAGEMENT SYSTEM
========================================

1. Create Account
2. Deposit Money
3. Withdraw Money
4. Transfer Money
5. Check Balance
6. View Account Details
7. Search Account
8. View Transaction History
9. Display All Accounts
10. Close Account
11. Exit

Select an option: 1

--- Create New Bank Account ---
1. Savings Account (Minimum Balance: $500.00 default)
2. Current Account (Overdraft Limit: $1,000.00 default)
Select account type (1 or 2): 1
Enter account holder name: Alice Johnson
Enter initial deposit amount: 1500.00
Enter minimum balance (press Enter for default $500.00): 

Account created successfully!
Account Number   : ACC100001
Account Type     : Savings Account
Account Holder   : Alice Johnson
Status           : Active
Current Balance  : $1,500.00
Available Funds  : $1,000.00
Minimum Balance  : $500.00
Created At       : 2026-12-08 20:42:16
```
