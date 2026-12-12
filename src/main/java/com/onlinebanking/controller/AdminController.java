package com.onlinebanking.controller;

import com.onlinebanking.dto.*;
import com.onlinebanking.entity.TransactionType;
import com.onlinebanking.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller exposing all Admin Banking Management APIs.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    // --- Dashboard Statistics ---

    @GetMapping("/dashboard/stats")
    public ResponseEntity<ApiResponse<AdminStatsDto>> getStats() {
        return ResponseEntity.ok(ApiResponse.ok("Dashboard statistics loaded", adminService.getDashboardStats()));
    }

    // --- Customer Management ---

    @GetMapping("/customers")
    public ResponseEntity<ApiResponse<List<UserProfileDto>>> getAllCustomers(
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.ok("Customers loaded", adminService.getAllCustomers(search)));
    }

    @PutMapping("/customers/{id}")
    public ResponseEntity<ApiResponse<UserProfileDto>> updateCustomer(
            @PathVariable Long id,
            @Valid @RequestBody AdminUpdateCustomerRequest request) {
        UserProfileDto updated = adminService.updateCustomer(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Customer details updated successfully", updated));
    }

    @PatchMapping("/customers/{id}/status")
    public ResponseEntity<ApiResponse<UserProfileDto>> updateCustomerStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest request) {
        UserProfileDto updated = adminService.updateCustomerStatus(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Customer status updated to " + updated.getStatus(), updated));
    }

    // --- Bank Account Management ---

    @GetMapping("/accounts")
    public ResponseEntity<ApiResponse<List<AccountDto>>> getAllAccounts(
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.ok("Accounts loaded", adminService.getAllAccounts(search)));
    }

    @PostMapping("/accounts")
    public ResponseEntity<ApiResponse<AccountDto>> createAccount(
            @Valid @RequestBody CreateAccountRequest request) {
        AccountDto created = adminService.createAccountForCustomer(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Bank account created successfully", created));
    }

    @PatchMapping("/accounts/{id}/status")
    public ResponseEntity<ApiResponse<AccountDto>> updateAccountStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest request) {
        AccountDto updated = adminService.updateAccountStatus(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Account status updated to " + updated.getStatus(), updated));
    }

    // --- Transaction Monitoring ---

    @GetMapping("/transactions")
    public ResponseEntity<ApiResponse<List<TransactionDto>>> getAllTransactions(
            @RequestParam(required = false) TransactionType type) {
        return ResponseEntity.ok(ApiResponse.ok("Transactions loaded", adminService.getAllTransactions(type)));
    }

    // --- Banking Reports ---

    @GetMapping("/reports/summary")
    public ResponseEntity<ApiResponse<BankingReportDto>> generateReport() {
        return ResponseEntity.ok(ApiResponse.ok("Banking report generated", adminService.generateBankingReport()));
    }

    @GetMapping("/reports/export")
    public ResponseEntity<byte[]> exportReportCsv() {
        byte[] csvBytes = adminService.exportBankingReportCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"banking-system-report.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvBytes);
    }
}
