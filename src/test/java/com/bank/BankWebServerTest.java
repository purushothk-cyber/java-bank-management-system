package com.bank;

import com.bank.repository.FileAccountRepository;
import com.bank.repository.FileTransactionRepository;
import com.bank.service.Bank;
import com.bank.web.BankWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class BankWebServerTest {

    @TempDir
    Path tempDir;

    private BankWebServer server;
    private HttpClient client;

    @BeforeEach
    void setUp() throws IOException {
        Bank bank = new Bank(
                new FileAccountRepository(tempDir.resolve("accounts.dat")),
                new FileTransactionRepository(tempDir.resolve("transactions.dat"))
        );
        server = new BankWebServer(bank, 0);
        server.start();
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void servesWebDashboardAssets() throws Exception {
        HttpResponse<String> html = get("/");
        assertEquals(200, html.statusCode());
        assertTrue(html.body().contains("Java Bank Management System"));

        HttpResponse<String> css = get("/styles.css");
        assertEquals(200, css.statusCode());
        assertTrue(css.body().contains(".topbar"));

        HttpResponse<String> js = get("/app.js");
        assertEquals(200, js.statusCode());
        assertTrue(js.body().contains("/api/accounts"));
    }

    @Test
    void endToEndBankingWorkflowThroughHttpApi() throws Exception {
        // Create Savings Account
        HttpResponse<String> createSavings = post("/api/accounts",
                "{\"accountType\":\"SAVINGS\",\"holderName\":\"Alice Johnson\",\"initialDeposit\":1500.00}");
        assertEquals(201, createSavings.statusCode());
        assertTrue(createSavings.body().contains("\"accountNumber\":\"ACC100001\""));

        // Create Current Account with custom overdraft
        HttpResponse<String> createCurrent = post("/api/accounts",
                "{\"accountType\":\"CURRENT\",\"holderName\":\"Bob Smith\",\"initialDeposit\":\"300.00\",\"policyLimit\":\"500.00\"}");
        assertEquals(201, createCurrent.statusCode());
        assertTrue(createCurrent.body().contains("\"accountNumber\":\"ACC100002\""));

        // Deposit into Savings
        HttpResponse<String> deposit = post("/api/accounts/ACC100001/deposit",
                "{\"amount\":\"250.50\",\"description\":\"Bonus\"}");
        assertEquals(200, deposit.statusCode());
        assertTrue(deposit.body().contains("\"balance\":\"1750.50\""));

        // Withdraw within Current overdraft
        HttpResponse<String> withdraw = post("/api/accounts/ACC100002/withdraw",
                "{\"amount\":\"600.00\",\"description\":\"Equipment\"}");
        assertEquals(200, withdraw.statusCode());
        assertTrue(withdraw.body().contains("\"balance\":\"-300.00\""));

        // Reject exceeding overdraft
        HttpResponse<String> overdraw = post("/api/accounts/ACC100002/withdraw",
                "{\"amount\":\"250.00\"}");
        assertEquals(400, overdraw.statusCode());
        assertTrue(overdraw.body().contains("overdraft"));

        // Transfer from Savings to Current
        HttpResponse<String> transfer = post("/api/transfers",
                "{\"fromAccountNumber\":\"ACC100001\",\"toAccountNumber\":\"ACC100002\",\"amount\":\"400.00\",\"description\":\"Invoice\"}");
        assertEquals(200, transfer.statusCode());
        assertTrue(transfer.body().contains("\"balance\":\"1350.50\""));
        assertTrue(transfer.body().contains("\"balance\":\"100.00\""));

        // Search accounts
        HttpResponse<String> search = get("/api/accounts?q=Alice");
        assertEquals(200, search.statusCode());
        assertTrue(search.body().contains("ACC100001"));
        assertFalse(search.body().contains("ACC100002"));

        // Transaction history
        HttpResponse<String> history = get("/api/accounts/ACC100001/transactions");
        assertEquals(200, history.statusCode());
        assertTrue(history.body().contains("TRANSFER_OUT"));

        // Close account and verify subsequent operations return 409 Conflict
        HttpResponse<String> close = post("/api/accounts/ACC100002/close", "{}");
        assertEquals(200, close.statusCode());
        assertTrue(close.body().contains("\"disbursedAmount\":\"100.00\""));

        HttpResponse<String> closedDeposit = post("/api/accounts/ACC100002/deposit", "{\"amount\":\"10.00\"}");
        assertEquals(409, closedDeposit.statusCode());

        // Missing account returns 404
        HttpResponse<String> missing = get("/api/accounts/ACC999999");
        assertEquals(404, missing.statusCode());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(server.getBaseUrl() + path))
                .GET()
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String jsonBody) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(server.getBaseUrl() + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
