package com.onlinebanking.controller;

import com.onlinebanking.dto.*;
import com.onlinebanking.entity.TransactionType;
import com.onlinebanking.service.CustomerService;
import com.onlinebanking.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller exposing all Customer Banking Module APIs.
 */
@RestController
@RequestMapping("/api/customer")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerController {

    private final CustomerService customerService;
    private final TransactionService transactionService;

    public CustomerController(CustomerService customerService, TransactionService transactionService) {
        this.customerService = customerService;
        this.transactionService = transactionService;
    }

    // --- Profile Management ---

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<UserProfileDto>> getProfile(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Profile loaded", customerService.getProfile(auth.getName())));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<UserProfileDto>> updateProfile(
            Authentication auth,
            @Valid @RequestBody UpdateProfileRequest request) {
        UserProfileDto updated = customerService.updateProfile(auth.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Profile updated successfully", updated));
    }

    // --- Bank Accounts & Balance Enquiry ---

    @GetMapping("/accounts")
    public ResponseEntity<ApiResponse<List<AccountDto>>> getAccounts(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Accounts loaded", customerService.getMyAccounts(auth.getName())));
    }

    @GetMapping("/accounts/{accountNumber}/balance")
    public ResponseEntity<ApiResponse<AccountDto>> checkBalance(
            Authentication auth,
            @PathVariable String accountNumber) {
        AccountDto account = customerService.getAccountBalance(auth.getName(), accountNumber);
        return ResponseEntity.ok(ApiResponse.ok("Account balance fetched", account));
    }

    @PostMapping("/accounts")
    public ResponseEntity<ApiResponse<AccountDto>> openAccount(
            Authentication auth,
            @Valid @RequestBody CreateAccountRequest request) {
        AccountDto created = customerService.openAdditionalAccount(auth.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("New bank account opened successfully", created));
    }

    // --- Deposit, Withdrawal & Fund Transfer ---

    @PostMapping("/transactions/deposit")
    public ResponseEntity<ApiResponse<TransactionDto>> deposit(
            Authentication auth,
            @Valid @RequestBody TransactionRequest request) {
        TransactionDto tx = transactionService.deposit(auth.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Deposit completed successfully", tx));
    }

    @PostMapping("/transactions/withdraw")
    public ResponseEntity<ApiResponse<TransactionDto>> withdraw(
            Authentication auth,
            @Valid @RequestBody TransactionRequest request) {
        TransactionDto tx = transactionService.withdraw(auth.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Withdrawal completed successfully", tx));
    }

    @PostMapping("/transactions/transfer")
    public ResponseEntity<ApiResponse<TransactionDto>> transfer(
            Authentication auth,
            @Valid @RequestBody TransferRequest request) {
        TransactionDto tx = transactionService.transfer(auth.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Fund transfer completed successfully", tx));
    }

    // --- Transaction History & Statement Download ---

    @GetMapping("/transactions")
    public ResponseEntity<ApiResponse<List<TransactionDto>>> getTransactionHistory(
            Authentication auth,
            @RequestParam(required = false) String accountNumber,
            @RequestParam(required = false) TransactionType type) {
        List<TransactionDto> history = transactionService.getCustomerTransactions(auth.getName(), accountNumber, type);
        return ResponseEntity.ok(ApiResponse.ok("Transaction history loaded", history));
    }

    @GetMapping("/transactions/statement")
    public ResponseEntity<byte[]> downloadStatement(
            Authentication auth,
            @RequestParam(required = false) String accountNumber) {
        byte[] csvBytes = transactionService.generateCsvStatement(auth.getName(), accountNumber);
        String filename = (accountNumber != null && !accountNumber.isBlank())
                ? "statement-" + accountNumber + ".csv"
                : "account-statement.csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvBytes);
    }

    // --- Beneficiaries ---

    @GetMapping("/beneficiaries")
    public ResponseEntity<ApiResponse<List<BeneficiaryDto>>> getBeneficiaries(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Beneficiaries loaded", customerService.getBeneficiaries(auth.getName())));
    }

    @PostMapping("/beneficiaries")
    public ResponseEntity<ApiResponse<BeneficiaryDto>> addBeneficiary(
            Authentication auth,
            @Valid @RequestBody BeneficiaryRequest request) {
        BeneficiaryDto saved = customerService.addBeneficiary(auth.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Beneficiary added successfully", saved));
    }

    @DeleteMapping("/beneficiaries/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteBeneficiary(
            Authentication auth,
            @PathVariable Long id) {
        customerService.deleteBeneficiary(auth.getName(), id);
        return ResponseEntity.ok(ApiResponse.ok("Beneficiary removed", null));
    }
}
