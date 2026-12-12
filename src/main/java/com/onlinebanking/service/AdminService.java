package com.onlinebanking.service;

import com.onlinebanking.dto.*;
import com.onlinebanking.entity.*;
import com.onlinebanking.exception.BadRequestException;
import com.onlinebanking.exception.ResourceNotFoundException;
import com.onlinebanking.repository.AccountRepository;
import com.onlinebanking.repository.TransactionRepository;
import com.onlinebanking.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Provides administrative operations: customer management, account lifecycle, transaction monitoring, and reports.
 */
@Service
public class AdminService {

    private static final DateTimeFormatter CSV_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final CustomerService customerService;
    private final TransactionService transactionService;
    private final AccountNumberGenerator accountNumberGenerator;

    public AdminService(
            UserRepository userRepository,
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            CustomerService customerService,
            TransactionService transactionService,
            AccountNumberGenerator accountNumberGenerator) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.customerService = customerService;
        this.transactionService = transactionService;
        this.accountNumberGenerator = accountNumberGenerator;
    }

    @Transactional(readOnly = true)
    public AdminStatsDto getDashboardStats() {
        AdminStatsDto stats = new AdminStatsDto();
        stats.setTotalCustomers(userRepository.countByRole(Role.CUSTOMER));
        stats.setActiveCustomers(userRepository.countByRoleAndStatus(Role.CUSTOMER, UserStatus.ACTIVE));
        stats.setTotalAccounts(accountRepository.count());
        stats.setActiveAccounts(accountRepository.countByStatus(AccountStatus.ACTIVE));
        stats.setBlockedAccounts(accountRepository.countByStatus(AccountStatus.BLOCKED));
        stats.setTotalTransactions(transactionRepository.count());
        stats.setTotalBankBalance(accountRepository.sumTotalBalance());
        stats.setTotalDeposits(transactionRepository.sumAmountByType(TransactionType.DEPOSIT));
        stats.setTotalWithdrawals(transactionRepository.sumAmountByType(TransactionType.WITHDRAWAL));
        stats.setTotalTransfers(transactionRepository.sumAmountByType(TransactionType.TRANSFER_OUT));
        return stats;
    }

    @Transactional(readOnly = true)
    public List<UserProfileDto> getAllCustomers(String search) {
        List<User> customers = userRepository.findByRoleOrderByCreatedAtDesc(Role.CUSTOMER);
        if (search != null && !search.isBlank()) {
            String query = search.trim().toLowerCase();
            customers = customers.stream()
                    .filter(u -> u.getFullName().toLowerCase().contains(query)
                            || u.getEmail().toLowerCase().contains(query)
                            || u.getPhone().contains(query))
                    .toList();
        }
        return customers.stream().map(customerService::toUserProfileDto).toList();
    }

    @Transactional
    public UserProfileDto updateCustomer(Long customerId, AdminUpdateCustomerRequest request) {
        User customer = userRepository.findById(customerId)
                .filter(u -> u.getRole() == Role.CUSTOMER)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + customerId));

        customer.setFullName(request.getFullName().trim());
        customer.setPhone(request.getPhone().trim());
        customer.setAddress(request.getAddress() != null ? request.getAddress().trim() : null);
        customer.setDateOfBirth(request.getDateOfBirth());

        return customerService.toUserProfileDto(userRepository.save(customer));
    }

    @Transactional
    public UserProfileDto updateCustomerStatus(Long customerId, StatusUpdateRequest request) {
        User customer = userRepository.findById(customerId)
                .filter(u -> u.getRole() == Role.CUSTOMER)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + customerId));

        try {
            UserStatus newStatus = UserStatus.valueOf(request.getStatus().trim().toUpperCase());
            customer.setStatus(newStatus);
            return customerService.toUserProfileDto(userRepository.save(customer));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid user status. Allowed values: ACTIVE, BLOCKED");
        }
    }

    @Transactional(readOnly = true)
    public List<AccountDto> getAllAccounts(String search) {
        List<Account> accounts = accountRepository.findAllByOrderByCreatedAtDesc();
        if (search != null && !search.isBlank()) {
            String query = search.trim().toLowerCase();
            accounts = accounts.stream()
                    .filter(a -> a.getAccountNumber().toLowerCase().contains(query)
                            || a.getUser().getFullName().toLowerCase().contains(query)
                            || a.getUser().getEmail().toLowerCase().contains(query))
                    .toList();
        }
        return accounts.stream().map(customerService::toAccountDto).toList();
    }

    @Transactional
    public AccountDto createAccountForCustomer(CreateAccountRequest request) {
        if (request.getUserId() == null) {
            throw new BadRequestException("Customer userId is required");
        }

        User customer = userRepository.findById(request.getUserId())
                .filter(u -> u.getRole() == Role.CUSTOMER)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + request.getUserId()));

        BigDecimal initialDeposit = request.getInitialDeposit() != null
                ? request.getInitialDeposit() : BigDecimal.ZERO;

        Account account = new Account();
        account.setAccountNumber(accountNumberGenerator.generateUniqueAccountNumber());
        account.setAccountType(request.getAccountType() != null ? request.getAccountType() : AccountType.SAVINGS);
        account.setBalance(initialDeposit);
        account.setStatus(AccountStatus.ACTIVE);
        if (request.getBranchName() != null && !request.getBranchName().isBlank()) {
            account.setBranchName(request.getBranchName().trim());
        }
        account.setUser(customer);
        Account saved = accountRepository.save(account);

        if (initialDeposit.compareTo(BigDecimal.ZERO) > 0) {
            Transaction tx = new Transaction();
            tx.setTransactionReference(accountNumberGenerator.generateTransactionReference());
            tx.setAccount(saved);
            tx.setTransactionType(TransactionType.DEPOSIT);
            tx.setAmount(initialDeposit);
            tx.setBalanceAfter(initialDeposit);
            tx.setDescription("Initial deposit by Admin");
            tx.setStatus(TransactionStatus.SUCCESS);
            transactionRepository.save(tx);
        }

        return customerService.toAccountDto(saved);
    }

    @Transactional
    public AccountDto updateAccountStatus(Long accountId, StatusUpdateRequest request) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found with id: " + accountId));

        try {
            AccountStatus newStatus = AccountStatus.valueOf(request.getStatus().trim().toUpperCase());
            account.setStatus(newStatus);
            return customerService.toAccountDto(accountRepository.save(account));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid account status. Allowed values: ACTIVE, BLOCKED, CLOSED");
        }
    }

    @Transactional(readOnly = true)
    public List<TransactionDto> getAllTransactions(TransactionType type) {
        List<Transaction> transactions = type != null
                ? transactionRepository.findByTransactionTypeOrderByCreatedAtDesc(type)
                : transactionRepository.findAllByOrderByCreatedAtDesc();
        return transactions.stream().map(transactionService::toTransactionDto).toList();
    }

    @Transactional(readOnly = true)
    public BankingReportDto generateBankingReport() {
        AdminStatsDto stats = getDashboardStats();

        BankingReportDto report = new BankingReportDto();
        report.setGeneratedAt(LocalDateTime.now());
        report.setSummary(stats);
        report.setDepositCount(transactionRepository.countByTransactionType(TransactionType.DEPOSIT));
        report.setWithdrawalCount(transactionRepository.countByTransactionType(TransactionType.WITHDRAWAL));
        report.setTransferOutCount(transactionRepository.countByTransactionType(TransactionType.TRANSFER_OUT));
        report.setNetCashFlow(stats.getTotalDeposits().subtract(stats.getTotalWithdrawals()));
        return report;
    }

    @Transactional(readOnly = true)
    public byte[] exportBankingReportCsv() {
        BankingReportDto report = generateBankingReport();
        AdminStatsDto s = report.getSummary();
        List<TransactionDto> transactions = getAllTransactions(null);

        StringBuilder csv = new StringBuilder();
        csv.append("ONLINE BANKING SYSTEM - ADMINISTRATIVE REPORT\n");
        csv.append("Generated At,").append(report.getGeneratedAt().format(CSV_DATE_FORMAT)).append('\n');
        csv.append("Total Customers,").append(s.getTotalCustomers()).append('\n');
        csv.append("Active Customers,").append(s.getActiveCustomers()).append('\n');
        csv.append("Total Accounts,").append(s.getTotalAccounts()).append('\n');
        csv.append("Active Accounts,").append(s.getActiveAccounts()).append('\n');
        csv.append("Blocked Accounts,").append(s.getBlockedAccounts()).append('\n');
        csv.append("Total Bank Holdings,").append(s.getTotalBankBalance()).append('\n');
        csv.append("Total Deposits (Count / Sum),").append(report.getDepositCount()).append(" / ").append(s.getTotalDeposits()).append('\n');
        csv.append("Total Withdrawals (Count / Sum),").append(report.getWithdrawalCount()).append(" / ").append(s.getTotalWithdrawals()).append('\n');
        csv.append("Total Transfers (Count / Sum),").append(report.getTransferOutCount()).append(" / ").append(s.getTotalTransfers()).append('\n');
        csv.append("Net Cash Flow (Deposits - Withdrawals),").append(report.getNetCashFlow()).append("\n\n");

        csv.append("TRANSACTION LEDGER\n");
        csv.append("Reference,Date & Time,Customer,Account,Type,Target Account,Amount,Balance After,Status,Description\n");
        for (TransactionDto tx : transactions) {
            csv.append(escapeCsv(tx.getTransactionReference())).append(',')
               .append(escapeCsv(tx.getCreatedAt() != null ? tx.getCreatedAt().format(CSV_DATE_FORMAT) : "")).append(',')
               .append(escapeCsv(tx.getCustomerName())).append(',')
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

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
