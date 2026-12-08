package com.bank.web;

import com.bank.model.Account;
import com.bank.model.Transaction;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight zero-dependency JSON serializer and flat-object parser for the embedded HTTP API.
 */
final class JsonCodec {

    private JsonCodec() {
    }

    static String escape(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(value.length() + 2);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (ch < 0x20) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    static String accountToJson(Account account) {
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        appendField(sb, "accountNumber", account.getAccountNumber(), true);
        appendField(sb, "accountType", account.getAccountType().name(), true);
        appendField(sb, "accountTypeDisplay", account.getAccountType().getDisplayName(), true);
        appendField(sb, "holderName", account.getAccountHolderName(), true);
        appendField(sb, "status", account.getStatus().name(), true);
        appendField(sb, "statusDisplay", account.getStatus().getDisplayName(), true);
        appendField(sb, "balance", account.getBalance().toPlainString(), true);
        appendField(sb, "availableFunds", account.getAvailableFunds().toPlainString(), true);
        appendField(sb, "policyLimit", account.getPolicyLimit().toPlainString(), true);
        appendField(sb, "policyLabel",
                account.getAccountType().name().equals("SAVINGS") ? "Minimum Balance" : "Overdraft Limit", true);
        appendField(sb, "createdAt", account.getCreatedAt().toString(), true);
        appendField(sb, "closedAt", account.getClosedAt() == null ? null : account.getClosedAt().toString(), false);
        sb.append('}');
        return sb.toString();
    }

    static String accountsToJson(List<Account> accounts) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < accounts.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(accountToJson(accounts.get(i)));
        }
        sb.append(']');
        return sb.toString();
    }

    static String transactionToJson(Transaction tx) {
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        appendField(sb, "transactionId", tx.getTransactionId(), true);
        appendField(sb, "accountNumber", tx.getAccountNumber(), true);
        appendField(sb, "type", tx.getType().name(), true);
        appendField(sb, "typeDisplay", tx.getType().getDisplayName(), true);
        appendField(sb, "amount", tx.getAmount().toPlainString(), true);
        appendField(sb, "balanceAfter", tx.getBalanceAfter().toPlainString(), true);
        appendField(sb, "relatedAccountNumber", tx.getRelatedAccountNumber(), true);
        appendField(sb, "description", tx.getDescription(), true);
        appendField(sb, "timestamp", tx.getTimestamp().toString(), false);
        sb.append('}');
        return sb.toString();
    }

    static String transactionsToJson(List<Transaction> transactions) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < transactions.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(transactionToJson(transactions.get(i)));
        }
        sb.append(']');
        return sb.toString();
    }

    static String errorJson(String message) {
        return "{\"error\":" + escape(message == null ? "Unexpected error" : message) + "}";
    }

    private static void appendField(StringBuilder sb, String key, String value, boolean comma) {
        sb.append(escape(key)).append(':').append(escape(value));
        if (comma) {
            sb.append(',');
        }
    }

    /**
     * Parses a flat JSON object (such as REST request bodies) into string key/value pairs.
     * Supports string, numeric, boolean, and null values.
     */
    static Map<String, String> parseObject(String json) {
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        Parser parser = new Parser(json);
        return parser.parseObject();
    }

    private static final class Parser {
        private final String input;
        private int pos;

        Parser(String input) {
            this.input = input;
        }

        Map<String, String> parseObject() {
            Map<String, String> map = new LinkedHashMap<>();
            skipWhitespace();
            expect('{');
            skipWhitespace();
            if (peek('}')) {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                skipWhitespace();
                String value = parseScalarValue();
                map.put(key, value);
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                } else if (peek('}')) {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Malformed JSON near position " + pos);
                }
            }
            skipWhitespace();
            if (pos != input.length()) {
                throw new IllegalArgumentException("Unexpected trailing characters in JSON body.");
            }
            return map;
        }

        private String parseScalarValue() {
            if (pos >= input.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON input.");
            }
            char ch = input.charAt(pos);
            if (ch == '"') {
                return parseString();
            }
            if (input.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            if (input.startsWith("true", pos)) {
                pos += 4;
                return "true";
            }
            if (input.startsWith("false", pos)) {
                pos += 5;
                return "false";
            }
            int start = pos;
            while (pos < input.length()) {
                char c = input.charAt(pos);
                if (c == ',' || c == '}' || Character.isWhitespace(c)) {
                    break;
                }
                pos++;
            }
            String token = input.substring(start, pos);
            if (token.isEmpty()) {
                throw new IllegalArgumentException("Invalid JSON value near position " + pos);
            }
            return token;
        }

        private String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < input.length()) {
                char ch = input.charAt(pos++);
                if (ch == '"') {
                    return sb.toString();
                }
                if (ch == '\\') {
                    if (pos >= input.length()) {
                        throw new IllegalArgumentException("Unterminated escape in JSON string.");
                    }
                    char esc = input.charAt(pos++);
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > input.length()) {
                                throw new IllegalArgumentException("Invalid unicode escape in JSON.");
                            }
                            int codePoint = Integer.parseInt(input.substring(pos, pos + 4), 16);
                            sb.append((char) codePoint);
                            pos += 4;
                        }
                        default -> throw new IllegalArgumentException("Invalid JSON escape: \\" + esc);
                    }
                } else {
                    sb.append(ch);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string.");
        }

        private void skipWhitespace() {
            while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) {
                pos++;
            }
        }

        private void expect(char expected) {
            if (pos >= input.length() || input.charAt(pos) != expected) {
                throw new IllegalArgumentException("Expected '" + expected + "' near position " + pos);
            }
            pos++;
        }

        private boolean peek(char ch) {
            return pos < input.length() && input.charAt(pos) == ch;
        }
    }
}
