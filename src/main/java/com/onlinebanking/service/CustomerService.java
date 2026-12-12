package com.onlinebanking.service;

import com.onlinebanking.dto.*;
import com.onlinebanking.entity.*;
import com.onlinebanking.exception.BadRequestException;
import com.onlinebanking.exception.ResourceNotFoundException;
import com.onlinebanking.exception.UnauthorizedAccessException;
import com.onlinebanking.repository.AccountRepository;
import com.onlinebanking.repository.BeneficiaryRepository;
import com.onlinebanking.repository.TransactionRepository;
import com.onlinebanking.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Provides customer profile, bank account, and beneficiary management operations.
 */
@Service
public class CustomerService {

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final BeneficiaryRepository beneficiaryRepository;
    private final TransactionRepository transactionRepository;
    private final AccountNumberGenerator accountNumberGenerator;

    public CustomerService(
            UserRepository userRepository,
            AccountRepository accountRepository,
            BeneficiaryRepository beneficiaryRepository,
            TransactionRepository transactionRepository,
            AccountNumberGenerator accountNumberGenerator) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.beneficiaryRepository = beneficiaryRepository;
        this.transactionRepository = transactionRepository;
        this.accountNumberGenerator = accountNumberGenerator;
    }

    public User getAuthenticatedUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
    }

    @Transactional(readOnly = true)
    public UserProfileDto getProfile(String email) {
        User user = getAuthenticatedUser(email);
        return toUserProfileDto(user);
    }

    @Transactional
    public UserProfileDto updateProfile(String email, UpdateProfileRequest request) {
        User user = getAuthenticatedUser(email);
        user.setFullName(request.getFullName().trim());
        user.setPhone(request.getPhone().trim());
        user.setAddress(request.getAddress() != null ? request.getAddress().trim() : null);
        user.setDateOfBirth(request.getDateOfBirth());
        User saved = userRepository.save(user);
        return toUserProfileDto(saved);
    }

    @Transactional(readOnly = true)
    public List<AccountDto> getMyAccounts(String email) {
        User user = getAuthenticatedUser(email);
        return accountRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toAccountDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountDto getAccountBalance(String email, String accountNumber) {
        User user = getAuthenticatedUser(email);
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));
        if (!account.getUser().getId().equals(user.getId())) {
            throw new UnauthorizedAccessException("You are not authorized to access this bank account");
        }
        return toAccountDto(account);
    }

    @Transactional
    public AccountDto openAdditionalAccount(String email, CreateAccountRequest request) {
        User user = getAuthenticatedUser(email);
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BadRequestException("Blocked customers cannot open new accounts");
        }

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
        account.setUser(user);
        Account saved = accountRepository.save(account);

        if (initialDeposit.compareTo(BigDecimal.ZERO) > 0) {
            Transaction tx = new Transaction();
            tx.setTransactionReference(accountNumberGenerator.generateTransactionReference());
            tx.setAccount(saved);
            tx.setTransactionType(TransactionType.DEPOSIT);
            tx.setAmount(initialDeposit);
            tx.setBalanceAfter(initialDeposit);
            tx.setDescription("Opening account deposit");
            tx.setStatus(TransactionStatus.SUCCESS);
            transactionRepository.save(tx);
        }

        return toAccountDto(saved);
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryDto> getBeneficiaries(String email) {
        User user = getAuthenticatedUser(email);
        return beneficiaryRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toBeneficiaryDto)
                .toList();
    }

    @Transactional
    public BeneficiaryDto addBeneficiary(String email, BeneficiaryRequest request) {
        User user = getAuthenticatedUser(email);
        String targetAccNum = request.getAccountNumber().trim();

        if (beneficiaryRepository.existsByUserIdAndAccountNumber(user.getId(), targetAccNum)) {
            throw new BadRequestException("This account number is already in your beneficiaries list");
        }

        Beneficiary beneficiary = new Beneficiary();
        beneficiary.setUser(user);
        beneficiary.setBeneficiaryName(request.getBeneficiaryName().trim());
        beneficiary.setAccountNumber(targetAccNum);
        beneficiary.setBankName(
                request.getBankName() != null && !request.getBankName().isBlank()
                        ? request.getBankName().trim() : "Online Banking System");
        beneficiary.setIfscCode(
                request.getIfscCode() != null && !request.getIfscCode().isBlank()
                        ? request.getIfscCode().trim().toUpperCase() : "OBS0001001");
        beneficiary.setNickname(request.getNickname() != null ? request.getNickname().trim() : null);

        return toBeneficiaryDto(beneficiaryRepository.save(beneficiary));
    }

    @Transactional
    public void deleteBeneficiary(String email, Long beneficiaryId) {
        User user = getAuthenticatedUser(email);
        Beneficiary beneficiary = beneficiaryRepository.findByIdAndUserId(beneficiaryId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Beneficiary not found"));
        beneficiaryRepository.delete(beneficiary);
    }

    public UserProfileDto toUserProfileDto(User user) {
        UserProfileDto dto = new UserProfileDto();
        dto.setId(user.getId());
        dto.setFullName(user.getFullName());
        dto.setEmail(user.getEmail());
        dto.setPhone(user.getPhone());
        dto.setAddress(user.getAddress());
        dto.setDateOfBirth(user.getDateOfBirth());
        dto.setRole(user.getRole());
        dto.setStatus(user.getStatus());
        dto.setCreatedAt(user.getCreatedAt());
        dto.setAccountCount(accountRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).size());
        return dto;
    }

    public AccountDto toAccountDto(Account account) {
        AccountDto dto = new AccountDto();
        dto.setId(account.getId());
        dto.setAccountNumber(account.getAccountNumber());
        dto.setAccountType(account.getAccountType());
        dto.setBalance(account.getBalance());
        dto.setStatus(account.getStatus());
        dto.setIfscCode(account.getIfscCode());
        dto.setBranchName(account.getBranchName());
        dto.setCustomerId(account.getUser().getId());
        dto.setCustomerName(account.getUser().getFullName());
        dto.setCustomerEmail(account.getUser().getEmail());
        dto.setCreatedAt(account.getCreatedAt());
        return dto;
    }

    private BeneficiaryDto toBeneficiaryDto(Beneficiary b) {
        BeneficiaryDto dto = new BeneficiaryDto();
        dto.setId(b.getId());
        dto.setBeneficiaryName(b.getBeneficiaryName());
        dto.setAccountNumber(b.getAccountNumber());
        dto.setBankName(b.getBankName());
        dto.setIfscCode(b.getIfscCode());
        dto.setNickname(b.getNickname());
        dto.setCreatedAt(b.getCreatedAt());
        return dto;
    }
}
