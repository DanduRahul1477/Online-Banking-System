package com.onlinebanking.service;

import com.onlinebanking.repository.AccountRepository;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Generates unique bank account numbers and transaction reference IDs.
 */
@Component
public class AccountNumberGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter REF_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final AccountRepository accountRepository;

    public AccountNumberGenerator(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    /**
     * Generates a unique 12-digit account number prefixed with '1001'.
     */
    public String generateUniqueAccountNumber() {
        String candidate;
        do {
            long suffix = 10_000_000L + (long) (RANDOM.nextDouble() * 90_000_000L);
            candidate = "1001" + suffix;
        } while (accountRepository.existsByAccountNumber(candidate));
        return candidate;
    }

    /**
     * Generates a unique human-readable transaction reference ID.
     */
    public String generateTransactionReference() {
        String timestamp = LocalDateTime.now().format(REF_TIME_FORMAT);
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "TXN" + timestamp + suffix;
    }
}
