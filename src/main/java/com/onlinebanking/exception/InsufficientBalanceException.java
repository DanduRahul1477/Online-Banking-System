package com.onlinebanking.exception;

/**
 * Thrown when an account lacks sufficient funds for withdrawal or transfer.
 */
public class InsufficientBalanceException extends RuntimeException {
    public InsufficientBalanceException(String message) {
        super(message);
    }
}
