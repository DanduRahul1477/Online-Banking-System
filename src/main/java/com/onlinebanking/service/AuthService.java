package com.onlinebanking.service;

import com.onlinebanking.dto.AuthResponse;
import com.onlinebanking.dto.LoginRequest;
import com.onlinebanking.dto.RegisterRequest;
import com.onlinebanking.entity.*;
import com.onlinebanking.exception.BadRequestException;
import com.onlinebanking.exception.ResourceNotFoundException;
import com.onlinebanking.repository.AccountRepository;
import com.onlinebanking.repository.UserRepository;
import com.onlinebanking.security.JwtUtil;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Handles customer registration and user authentication (Customer & Admin).
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final AccountNumberGenerator accountNumberGenerator;

    public AuthService(
            UserRepository userRepository,
            AccountRepository accountRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtUtil jwtUtil,
            AccountNumberGenerator accountNumberGenerator) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
        this.accountNumberGenerator = accountNumberGenerator;
    }

    @Transactional
    public AuthResponse registerCustomer(RegisterRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("An account with this email already exists");
        }

        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone().trim());
        user.setAddress(request.getAddress() != null ? request.getAddress().trim() : null);
        user.setDateOfBirth(request.getDateOfBirth());
        user.setRole(Role.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        User savedUser = userRepository.save(user);

        Account account = new Account();
        account.setAccountNumber(accountNumberGenerator.generateUniqueAccountNumber());
        account.setAccountType(request.getAccountType() != null ? request.getAccountType() : AccountType.SAVINGS);
        account.setBalance(BigDecimal.ZERO);
        account.setStatus(AccountStatus.ACTIVE);
        account.setUser(savedUser);
        Account savedAccount = accountRepository.save(account);

        String token = jwtUtil.generateToken(savedUser.getEmail(), savedUser.getRole().name());

        return new AuthResponse(
                token,
                savedUser.getId(),
                savedUser.getFullName(),
                savedUser.getEmail(),
                savedUser.getRole(),
                savedAccount.getAccountNumber()
        );
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.getPassword())
        );

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<Account> accounts = accountRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        String primaryAccountNumber = accounts.isEmpty() ? null : accounts.get(0).getAccountNumber();

        String token = jwtUtil.generateToken(user.getEmail(), user.getRole().name());

        return new AuthResponse(
                token,
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                primaryAccountNumber
        );
    }
}
