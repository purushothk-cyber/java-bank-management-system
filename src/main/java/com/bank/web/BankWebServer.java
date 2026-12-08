package com.bank.web;

import com.bank.exception.AccountClosedException;
import com.bank.exception.AccountNotFoundException;
import com.bank.exception.BankException;
import com.bank.model.Account;
import com.bank.model.AccountType;
import com.bank.model.Transaction;
import com.bank.service.BankingService;
import com.bank.util.InputValidator;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Embedded zero-dependency HTTP server exposing the banking system over a REST API and web UI.
 */
public class BankWebServer {

    private static final Map<String, String> STATIC_RESOURCES = Map.of(
            "/", "/web/index.html",
            "/index.html", "/web/index.html",
            "/styles.css", "/web/styles.css",
            "/app.js", "/web/app.js"
    );

    private final BankingService bankingService;
    private final HttpServer server;
    private final ExecutorService executor;

    public BankWebServer(BankingService bankingService, int port) throws IOException {
        this.bankingService = Objects.requireNonNull(bankingService, "BankingService cannot be null.");
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        this.executor = Executors.newFixedThreadPool(8);
        this.server.setExecutor(executor);
        registerContexts();
    }

    private void registerContexts() {
        server.createContext("/api/", this::handleApiRequest);
        server.createContext("/", this::handleStaticRequest);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    public String getBaseUrl() {
        return "http://localhost:" + getPort();
    }

    private void handleStaticRequest(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendJson(exchange, 405, JsonCodec.errorJson("Method not allowed."));
                return;
            }
            String path = exchange.getRequestURI().getPath();
            String resourcePath = STATIC_RESOURCES.get(path);
            if (resourcePath == null) {
                sendText(exchange, 404, "text/plain; charset=utf-8", "404 Not Found");
                return;
            }

            try (InputStream is = BankWebServer.class.getResourceAsStream(resourcePath)) {
                if (is == null) {
                    sendText(exchange, 500, "text/plain; charset=utf-8",
                            "Web asset missing from classpath: " + resourcePath);
                    return;
                }
                byte[] bytes = is.readAllBytes();
                exchange.getResponseHeaders().set("Content-Type", resolveContentType(resourcePath));
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
            }
        }
    }

    private void handleApiRequest(HttpExchange exchange) throws IOException {
        try (exchange) {
            String method = exchange.getRequestMethod().toUpperCase(Locale.ROOT);
            String path = exchange.getRequestURI().getPath();
            Map<String, String> query = parseQueryParams(exchange.getRequestURI().getRawQuery());

            try {
                if ("GET".equals(method) && "/api/health".equals(path)) {
                    sendJson(exchange, 200, "{\"status\":\"ok\"}");
                    return;
                }

                if ("/api/accounts".equals(path)) {
                    if ("GET".equals(method)) {
                        handleListAccounts(exchange, query);
                        return;
                    }
                    if ("POST".equals(method)) {
                        handleCreateAccount(exchange);
                        return;
                    }
                    sendJson(exchange, 405, JsonCodec.errorJson("Method not allowed."));
                    return;
                }

                if ("/api/transfers".equals(path)) {
                    if ("POST".equals(method)) {
                        handleTransfer(exchange);
                        return;
                    }
                    sendJson(exchange, 405, JsonCodec.errorJson("Method not allowed."));
                    return;
                }

                if (path.startsWith("/api/accounts/")) {
                    String remainder = path.substring("/api/accounts/".length());
                    String[] segments = remainder.split("/");
                    if (segments.length == 1 && !segments[0].isBlank()) {
                        String accountNumber = decodePathSegment(segments[0]);
                        if ("GET".equals(method)) {
                            Account account = bankingService.getAccountDetails(accountNumber);
                            sendJson(exchange, 200, JsonCodec.accountToJson(account));
                            return;
                        }
                        sendJson(exchange, 405, JsonCodec.errorJson("Method not allowed."));
                        return;
                    }
                    if (segments.length == 2 && !segments[0].isBlank()) {
                        String accountNumber = decodePathSegment(segments[0]);
                        String action = segments[1];
                        if ("GET".equals(method) && "transactions".equals(action)) {
                            List<Transaction> txs = bankingService.getTransactionHistory(accountNumber);
                            sendJson(exchange, 200, JsonCodec.transactionsToJson(txs));
                            return;
                        }
                        if ("POST".equals(method) && "deposit".equals(action)) {
                            handleDeposit(exchange, accountNumber);
                            return;
                        }
                        if ("POST".equals(method) && "withdraw".equals(action)) {
                            handleWithdraw(exchange, accountNumber);
                            return;
                        }
                        if ("POST".equals(method) && "close".equals(action)) {
                            handleCloseAccount(exchange, accountNumber);
                            return;
                        }
                    }
                }

                sendJson(exchange, 404, JsonCodec.errorJson("Endpoint not found: " + path));
            } catch (AccountNotFoundException ex) {
                sendJson(exchange, 404, JsonCodec.errorJson(ex.getMessage()));
            } catch (AccountClosedException ex) {
                sendJson(exchange, 409, JsonCodec.errorJson(ex.getMessage()));
            } catch (BankException | IllegalArgumentException ex) {
                sendJson(exchange, 400, JsonCodec.errorJson(ex.getMessage()));
            } catch (Exception ex) {
                sendJson(exchange, 500, JsonCodec.errorJson("Internal server error: " + ex.getMessage()));
            }
        }
    }

    private void handleListAccounts(HttpExchange exchange, Map<String, String> query) throws IOException {
        String search = query.get("q");
        String typeParam = query.get("type");
        boolean includeClosed = "true".equalsIgnoreCase(query.get("includeClosed"));

        List<Account> accounts;
        if (search != null && !search.isBlank()) {
            accounts = bankingService.searchAccounts(search);
        } else if (typeParam != null && !typeParam.isBlank() && !"ALL".equalsIgnoreCase(typeParam)) {
            AccountType type = AccountType.valueOf(typeParam.trim().toUpperCase(Locale.ROOT));
            accounts = bankingService.searchAccounts(type);
        } else if (includeClosed) {
            accounts = bankingService.getAllAccounts();
        } else {
            accounts = bankingService.getAllActiveAccounts();
        }

        if (!includeClosed && (search != null || (typeParam != null && !typeParam.isBlank()))) {
            accounts = accounts.stream().filter(Account::isActive).toList();
        }
        sendJson(exchange, 200, JsonCodec.accountsToJson(accounts));
    }

    private void handleCreateAccount(HttpExchange exchange) throws IOException {
        Map<String, String> body = readJsonBody(exchange);
        String holderName = body.get("holderName");
        String rawType = body.get("accountType");
        String rawDeposit = body.get("initialDeposit");
        String rawPolicy = body.get("policyLimit");

        if (rawType == null || rawType.isBlank()) {
            throw new IllegalArgumentException("Account type is required (SAVINGS or CURRENT).");
        }
        AccountType accountType;
        try {
            accountType = AccountType.valueOf(rawType.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid account type. Use SAVINGS or CURRENT.");
        }

        BigDecimal initialDeposit = InputValidator.parseNonNegativeAmount(rawDeposit, "Initial deposit");
        boolean hasCustomPolicy = rawPolicy != null && !rawPolicy.isBlank();

        Account created;
        if (accountType == AccountType.SAVINGS) {
            created = hasCustomPolicy
                    ? bankingService.createSavingsAccount(
                            holderName, initialDeposit, InputValidator.parseNonNegativeAmount(rawPolicy, "Minimum balance"))
                    : bankingService.createSavingsAccount(holderName, initialDeposit);
        } else {
            created = hasCustomPolicy
                    ? bankingService.createCurrentAccount(
                            holderName, initialDeposit, InputValidator.parseNonNegativeAmount(rawPolicy, "Overdraft limit"))
                    : bankingService.createCurrentAccount(holderName, initialDeposit);
        }

        sendJson(exchange, 201, JsonCodec.accountToJson(created));
    }

    private void handleDeposit(HttpExchange exchange, String accountNumber) throws IOException {
        Map<String, String> body = readJsonBody(exchange);
        BigDecimal amount = InputValidator.parsePositiveAmount(body.get("amount"));
        String description = body.get("description");

        Transaction tx = (description == null || description.isBlank())
                ? bankingService.deposit(accountNumber, amount)
                : bankingService.deposit(accountNumber, amount, description);
        Account updated = bankingService.getAccountDetails(accountNumber);

        String payload = "{\"account\":" + JsonCodec.accountToJson(updated)
                + ",\"transaction\":" + JsonCodec.transactionToJson(tx) + "}";
        sendJson(exchange, 200, payload);
    }

    private void handleWithdraw(HttpExchange exchange, String accountNumber) throws IOException {
        Map<String, String> body = readJsonBody(exchange);
        BigDecimal amount = InputValidator.parsePositiveAmount(body.get("amount"));
        String description = body.get("description");

        Transaction tx = (description == null || description.isBlank())
                ? bankingService.withdraw(accountNumber, amount)
                : bankingService.withdraw(accountNumber, amount, description);
        Account updated = bankingService.getAccountDetails(accountNumber);

        String payload = "{\"account\":" + JsonCodec.accountToJson(updated)
                + ",\"transaction\":" + JsonCodec.transactionToJson(tx) + "}";
        sendJson(exchange, 200, payload);
    }

    private void handleTransfer(HttpExchange exchange) throws IOException {
        Map<String, String> body = readJsonBody(exchange);
        String fromAccount = body.get("fromAccountNumber");
        String toAccount = body.get("toAccountNumber");
        BigDecimal amount = InputValidator.parsePositiveAmount(body.get("amount"));
        String description = body.get("description");

        if (description == null || description.isBlank()) {
            bankingService.transfer(fromAccount, toAccount, amount);
        } else {
            bankingService.transfer(fromAccount, toAccount, amount, description);
        }

        Account updatedFrom = bankingService.getAccountDetails(fromAccount);
        Account updatedTo = bankingService.getAccountDetails(toAccount);
        String payload = "{\"fromAccount\":" + JsonCodec.accountToJson(updatedFrom)
                + ",\"toAccount\":" + JsonCodec.accountToJson(updatedTo) + "}";
        sendJson(exchange, 200, payload);
    }

    private void handleCloseAccount(HttpExchange exchange, String accountNumber) throws IOException {
        BigDecimal disbursed = bankingService.closeAccount(accountNumber);
        Account closedAccount = bankingService.getAccountDetails(accountNumber);
        String payload = "{\"account\":" + JsonCodec.accountToJson(closedAccount)
                + ",\"disbursedAmount\":" + JsonCodec.escape(disbursed.toPlainString()) + "}";
        sendJson(exchange, 200, payload);
    }

    private Map<String, String> readJsonBody(HttpExchange exchange) throws IOException {
        byte[] bytes = exchange.getRequestBody().readAllBytes();
        String rawBody = new String(bytes, StandardCharsets.UTF_8);
        return JsonCodec.parseObject(rawBody);
    }

    private Map<String, String> parseQueryParams(String rawQuery) {
        Map<String, String> params = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return params;
        }
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq >= 0) {
                String key = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
                String val = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                params.put(key, val);
            } else if (!pair.isBlank()) {
                params.put(URLDecoder.decode(pair, StandardCharsets.UTF_8), "");
            }
        }
        return params;
    }

    private String decodePathSegment(String segment) {
        return URLDecoder.decode(segment, StandardCharsets.UTF_8);
    }

    private String resolveContentType(String resourcePath) {
        if (resourcePath.endsWith(".html")) {
            return "text/html; charset=utf-8";
        }
        if (resourcePath.endsWith(".css")) {
            return "text/css; charset=utf-8";
        }
        if (resourcePath.endsWith(".js")) {
            return "application/javascript; charset=utf-8";
        }
        return "application/octet-stream";
    }

    private void sendJson(HttpExchange exchange, int statusCode, String json) throws IOException {
        sendText(exchange, statusCode, "application/json; charset=utf-8", json);
    }

    private void sendText(HttpExchange exchange, int statusCode, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
