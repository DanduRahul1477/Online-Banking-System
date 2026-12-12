package com.onlinebanking.service;

import com.onlinebanking.dto.TransactionDto;
import com.onlinebanking.dto.TransactionRequest;
import com.onlinebanking.dto.TransferRequest;
import com.onlinebanking.entity.*;
import com.onlinebanking.exception.BadRequestException;
import com.onlinebanking.exception.InsufficientBalanceException;
import com.onlinebanking.exception.ResourceNotFoundException;
import com.onlinebanking.exception.UnauthorizedAccessException;
import com.onlinebanking.repository.AccountRepository;
import com.onlinebanking.repository.TransactionRepository;
import com.onlinebanking.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Handles atomic deposits, withdrawals, fund transfers, transaction history, and statement export.
 */
@Service
public class TransactionService {

    private static final DateTimeFormatter CSV_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final AccountNumberGenerator accountNumberGenerator;

    public TransactionService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            UserRepository userRepository,
            AccountNumberGenerator accountNumberGenerator) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.accountNumberGenerator = accountNumberGenerator;
    }

    @Transactional
    public TransactionDto deposit(String email, TransactionRequest request) {
        User user = getActiveUser(email);
        Account account = lockAccountByNumber(request.getAccountNumber().trim());
        verifyAccountOwnership(account, user);
        verifyAccountActive(account);

        BigDecimal newBalance = account.getBalance().add(request.getAmount());
        account.setBalance(newBalance);
        accountRepository.save(account);

        Transaction tx = new Transaction();
        tx.setTransactionReference(accountNumberGenerator.generateTransactionReference());
        tx.setAccount(account);
        tx.setTransactionType(TransactionType.DEPOSIT);
        tx.setAmount(request.getAmount());
        tx.setBalanceAfter(newBalance);
        tx.setDescription(hasText(request.getDescription()) ? request.getDescription().trim() : "Cash / Online Deposit");
        tx.setStatus(TransactionStatus.SUCCESS);

        return toTransactionDto(transactionRepository.save(tx));
    }

    @Transactional
    public TransactionDto withdraw(String email, TransactionRequest request) {
        User user = getActiveUser(email);
        Account account = lockAccountByNumber(request.getAccountNumber().trim());
        verifyAccountOwnership(account, user);
        verifyAccountActive(account);

        if (account.getBalance().compareTo(request.getAmount()) < 0) {
            throw new InsufficientBalanceException("Insufficient balance in account " + account.getAccountNumber());
        }

        BigDecimal newBalance = account.getBalance().subtract(request.getAmount());
        account.setBalance(newBalance);
        accountRepository.save(account);

        Transaction tx = new Transaction();
        tx.setTransactionReference(accountNumberGenerator.generateTransactionReference());
        tx.setAccount(account);
        tx.setTransactionType(TransactionType.WITHDRAWAL);
        tx.setAmount(request.getAmount());
        tx.setBalanceAfter(newBalance);
        tx.setDescription(hasText(request.getDescription()) ? request.getDescription().trim() : "Account Withdrawal");
        tx.setStatus(TransactionStatus.SUCCESS);

        return toTransactionDto(transactionRepository.save(tx));
    }

    @Transactional
    public TransactionDto transfer(String email, TransferRequest request) {
        User user = getActiveUser(email);
        String fromNumber = request.getFromAccountNumber().trim();
        String toNumber = request.getToAccountNumber().trim();

        if (fromNumber.equals(toNumber)) {
            throw new BadRequestException("Source and destination accounts cannot be the same");
        }

        // Lock accounts in deterministic lexicographical order to prevent database deadlocks
        Account firstLocked = lockAccountByNumber(fromNumber.compareTo(toNumber) <= 0 ? fromNumber : toNumber);
        Account secondLocked = lockAccountByNumber(fromNumber.compareTo(toNumber) <= 0 ? toNumber : fromNumber);

        Account sourceAccount = firstLocked.getAccountNumber().equals(fromNumber) ? firstLocked : secondLocked;
        Account targetAccount = firstLocked.getAccountNumber().equals(toNumber) ? firstLocked : secondLocked;

        verifyAccountOwnership(sourceAccount, user);
        verifyAccountActive(sourceAccount);

        if (targetAccount.getStatus() != AccountStatus.ACTIVE) {
            throw new BadRequestException("Destination account " + toNumber + " is not active");
        }
        if (sourceAccount.getBalance().compareTo(request.getAmount()) < 0) {
            throw new InsufficientBalanceException("Insufficient balance for transfer");
        }

        BigDecimal sourceNewBalance = sourceAccount.getBalance().subtract(request.getAmount());
        BigDecimal targetNewBalance = targetAccount.getBalance().add(request.getAmount());

        sourceAccount.setBalance(sourceNewBalance);
        targetAccount.setBalance(targetNewBalance);
        accountRepository.save(sourceAccount);
        accountRepository.save(targetAccount);

        String baseNote = hasText(request.getDescription())
                ? request.getDescription().trim()
                : "Fund Transfer";

        Transaction debitTx = new Transaction();
        debitTx.setTransactionReference(accountNumberGenerator.generateTransactionReference());
        debitTx.setAccount(sourceAccount);
        debitTx.setTargetAccount(targetAccount);
        debitTx.setTransactionType(TransactionType.TRANSFER_OUT);
        debitTx.setAmount(request.getAmount());
        debitTx.setBalanceAfter(sourceNewBalance);
        debitTx.setDescription(baseNote + " (To " + toNumber + ")");
        debitTx.setStatus(TransactionStatus.SUCCESS);
        Transaction savedDebit = transactionRepository.save(debitTx);

        Transaction creditTx = new Transaction();
        creditTx.setTransactionReference(accountNumberGenerator.generateTransactionReference());
        creditTx.setAccount(targetAccount);
        creditTx.setTargetAccount(sourceAccount);
        creditTx.setTransactionType(TransactionType.TRANSFER_IN);
        creditTx.setAmount(request.getAmount());
        creditTx.setBalanceAfter(targetNewBalance);
        creditTx.setDescription(baseNote + " (From " + fromNumber + ")");
        creditTx.setStatus(TransactionStatus.SUCCESS);
        transactionRepository.save(creditTx);

        return toTransactionDto(savedDebit);
    }

    @Transactional(readOnly = true)
    public List<TransactionDto> getCustomerTransactions(String email, String accountNumber, TransactionType type) {
        User user = getActiveUser(email);

        List<Transaction> transactions;
        if (hasText(accountNumber)) {
            Account account = accountRepository.findByAccountNumber(accountNumber.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));
            verifyAccountOwnership(account, user);
            if (type != null) {
                transactions = transactionRepository.findByAccountAccountNumberAndTransactionTypeOrderByCreatedAtDesc(
                        account.getAccountNumber(), type);
            } else {
                transactions = transactionRepository.findByAccountAccountNumberOrderByCreatedAtDesc(
                        account.getAccountNumber());
            }
        } else {
            transactions = transactionRepository.findByAccountUserIdOrderByCreatedAtDesc(user.getId());
            if (type != null) {
                transactions = transactions.stream()
                        .filter(tx -> tx.getTransactionType() == type)
                        .toList();
            }
        }

        return transactions.stream().map(this::toTransactionDto).toList();
    }

    @Transactional(readOnly = true)
    public byte[] generateCsvStatement(String email, String accountNumber) {
        List<TransactionDto> transactions = getCustomerTransactions(email, accountNumber, null);

        StringBuilder csv = new StringBuilder();
        csv.append("Transaction Reference,Date & Time,Account Number,Type,Counterparty Account,Amount,Balance After,Status,Description\n");

        for (TransactionDto tx : transactions) {
            csv.append(escapeCsv(tx.getTransactionReference())).append(',')
               .append(escapeCsv(tx.getCreatedAt() != null ? tx.getCreatedAt().format(CSV_DATE_FORMAT) : "")).append(',')
               .append(escapeCsv(tx.getAccountNumber())).append(',')
               .append(escapeCsv(tx.getTransactionType().name())).append(',')
               .append(escapeCsv(tx.getTargetAccountNumber() != null ? tx.getTargetAccountNumber() : "-")).append(',')
               .append(tx.getAmount()).append(',')
               .append(tx.getBalanceAfter()).append(',')
               .append(escapeCsv(tx.getStatus().name())).append(',')
               .append(escapeCsv(tx.getDescription() != null ? tx.getDescription() : ""))
               .append('\n');
        }

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    public TransactionDto toTransactionDto(Transaction tx) {
        TransactionDto dto = new TransactionDto();
        dto.setId(tx.getId());
        dto.setTransactionReference(tx.getTransactionReference());
        dto.setAccountNumber(tx.getAccount().getAccountNumber());
        dto.setCustomerName(tx.getAccount().getUser().getFullName());
        dto.setTargetAccountNumber(tx.getTargetAccount() != null ? tx.getTargetAccount().getAccountNumber() : null);
        dto.setTransactionType(tx.getTransactionType());
        dto.setAmount(tx.getAmount());
        dto.setBalanceAfter(tx.getBalanceAfter());
        dto.setDescription(tx.getDescription());
        dto.setStatus(tx.getStatus());
        dto.setCreatedAt(tx.getCreatedAt());
        return dto;
    }

    private User getActiveUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BadRequestException("Your user profile is blocked");
        }
        return user;
    }

    private Account lockAccountByNumber(String accountNumber) {
        return accountRepository.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));
    }

    private void verifyAccountOwnership(Account account, User user) {
        if (!account.getUser().getId().equals(user.getId())) {
            throw new UnauthorizedAccessException("You do not have permission to operate on account " + account.getAccountNumber());
        }
    }

    private void verifyAccountActive(Account account) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BadRequestException("Account " + account.getAccountNumber() + " is currently " + account.getStatus());
        }
    }

    private boolean hasText(String str) {
        return str != null && !str.isBlank();
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
