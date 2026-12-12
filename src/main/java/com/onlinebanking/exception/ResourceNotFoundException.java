package com.onlinebanking.exception;

/**
 * Thrown when a requested entity (User, Account, Beneficiary) is not found.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
