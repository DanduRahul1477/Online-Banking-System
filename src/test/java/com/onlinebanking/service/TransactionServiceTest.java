package com.onlinebanking.service;

import com.onlinebanking.dto.TransactionDto;
import com.onlinebanking.dto.TransactionRequest;
import com.onlinebanking.dto.TransferRequest;
import com.onlinebanking.entity.*;
import com.onlinebanking.exception.InsufficientBalanceException;
import com.onlinebanking.exception.UnauthorizedAccessException;
import com.onlinebanking.repository.AccountRepository;
import com.onlinebanking.repository.TransactionRepository;
import com.onlinebanking.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AccountNumberGenerator accountNumberGenerator;

    @InjectMocks
    private TransactionService transactionService;

    private User alice;
    private User bob;
    private Account aliceAccount;
    private Account bobAccount;

    @BeforeEach
    void setUp() {
        alice = new User();
        alice.setId(1L);
        alice.setFullName("Alice");
        alice.setEmail("alice@example.com");
        alice.setStatus(UserStatus.ACTIVE);

        bob = new User();
        bob.setId(2L);
        bob.setFullName("Bob");
        bob.setEmail("bob@example.com");
        bob.setStatus(UserStatus.ACTIVE);

        aliceAccount = new Account();
        aliceAccount.setId(10L);
        aliceAccount.setAccountNumber("100100000001");
        aliceAccount.setBalance(new BigDecimal("5000.00"));
        aliceAccount.setStatus(AccountStatus.ACTIVE);
        aliceAccount.setUser(alice);

        bobAccount = new Account();
        bobAccount.setId(20L);
        bobAccount.setAccountNumber("100100000002");
        bobAccount.setBalance(new BigDecimal("1000.00"));
        bobAccount.setStatus(AccountStatus.ACTIVE);
        bobAccount.setUser(bob);
    }

    @Test
    void depositUpdatesBalanceAndCreatesTransaction() {
        TransactionRequest req = new TransactionRequest();
        req.setAccountNumber("100100000001");
        req.setAmount(new BigDecimal("1500.00"));
        req.setDescription("Cash deposit");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(accountRepository.findByAccountNumberForUpdate("100100000001")).thenReturn(Optional.of(aliceAccount));
        when(accountNumberGenerator.generateTransactionReference()).thenReturn("TXN001");
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionDto result = transactionService.deposit("alice@example.com", req);

        assertEquals(new BigDecimal("6500.00"), aliceAccount.getBalance());
        assertEquals(TransactionType.DEPOSIT, result.getTransactionType());
        assertEquals(new BigDecimal("6500.00"), result.getBalanceAfter());
    }

    @Test
    void withdrawThrowsWhenInsufficientBalance() {
        TransactionRequest req = new TransactionRequest();
        req.setAccountNumber("100100000001");
        req.setAmount(new BigDecimal("9000.00"));

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(accountRepository.findByAccountNumberForUpdate("100100000001")).thenReturn(Optional.of(aliceAccount));

        assertThrows(InsufficientBalanceException.class,
                () -> transactionService.withdraw("alice@example.com", req));
    }

    @Test
    void transferMovesFundsBetweenAccountsAtomically() {
        TransferRequest req = new TransferRequest();
        req.setFromAccountNumber("100100000001");
        req.setToAccountNumber("100100000002");
        req.setAmount(new BigDecimal("2000.00"));
        req.setDescription("Rent");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(accountRepository.findByAccountNumberForUpdate("100100000001")).thenReturn(Optional.of(aliceAccount));
        when(accountRepository.findByAccountNumberForUpdate("100100000002")).thenReturn(Optional.of(bobAccount));
        when(accountNumberGenerator.generateTransactionReference()).thenReturn("TXN100", "TXN101");
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionDto result = transactionService.transfer("alice@example.com", req);

        assertEquals(new BigDecimal("3000.00"), aliceAccount.getBalance());
        assertEquals(new BigDecimal("3000.00"), bobAccount.getBalance());
        assertEquals(TransactionType.TRANSFER_OUT, result.getTransactionType());
        verify(transactionRepository, times(2)).save(any(Transaction.class));
    }

    @Test
    void transferRejectsUnauthorizedSourceAccount() {
        TransferRequest req = new TransferRequest();
        req.setFromAccountNumber("100100000002");
        req.setToAccountNumber("100100000001");
        req.setAmount(new BigDecimal("500.00"));

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(accountRepository.findByAccountNumberForUpdate("100100000001")).thenReturn(Optional.of(aliceAccount));
        when(accountRepository.findByAccountNumberForUpdate("100100000002")).thenReturn(Optional.of(bobAccount));

        assertThrows(UnauthorizedAccessException.class,
                () -> transactionService.transfer("alice@example.com", req));
    }
}
