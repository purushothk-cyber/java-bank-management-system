package com.bank;

import com.bank.repository.FileAccountRepository;
import com.bank.repository.FileTransactionRepository;
import com.bank.service.Bank;
import com.bank.service.BankingService;
import com.bank.web.BankWebServer;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;

/**
 * Web application entry point launching the embedded Java HTTP server and browser UI.
 */
public class WebMain {

    private static final int DEFAULT_PORT = 8080;

    public static void main(String[] args) throws IOException {
        int port = resolvePort(args);

        FileAccountRepository accountRepository = new FileAccountRepository();
        FileTransactionRepository transactionRepository = new FileTransactionRepository();
        for (String warning : accountRepository.getLoadWarnings()) {
            System.out.println("[Storage Warning] " + warning);
        }
        for (String warning : transactionRepository.getLoadWarnings()) {
            System.out.println("[Storage Warning] " + warning);
        }

        BankingService bank = new Bank(accountRepository, transactionRepository);
        BankWebServer server = new BankWebServer(bank, port);
        server.start();

        String url = server.getBaseUrl();
        System.out.println("========================================");
        System.out.println("   JAVA BANK MANAGEMENT SYSTEM (WEB)");
        System.out.println("========================================");
        System.out.println("Web UI available at : " + url);
        System.out.println("Data directory      : " + accountRepository.getStorageFile().toAbsolutePath().getParent());
        System.out.println("Press Ctrl+C to stop the server.");

        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        tryOpenBrowser(url, args);
    }

    private static int resolvePort(String[] args) {
        if (args != null) {
            for (String arg : args) {
                if (arg.startsWith("--port=")) {
                    return parsePortOrFail(arg.substring("--port=".length()));
                }
            }
        }
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            return parsePortOrFail(envPort.trim());
        }
        return DEFAULT_PORT;
    }

    private static int parsePortOrFail(String rawPort) {
        try {
            int port = Integer.parseInt(rawPort);
            if (port < 0 || port > 65535) {
                throw new IllegalArgumentException("Port out of range: " + port);
            }
            return port;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid port number: " + rawPort);
        }
    }

    private static void tryOpenBrowser(String url, String[] args) {
        if (args != null) {
            for (String arg : args) {
                if ("--no-browser".equalsIgnoreCase(arg)) {
                    return;
                }
            }
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
            }
        } catch (Exception ignored) {
            // Headless environments or restricted shells can simply open the printed URL manually.
        }
    }
}
