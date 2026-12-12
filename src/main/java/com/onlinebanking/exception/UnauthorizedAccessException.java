package com.onlinebanking.exception;

/**
 * Thrown when a user attempts to access or modify an account they do not own.
 */
public class UnauthorizedAccessException extends RuntimeException {
    public UnauthorizedAccessException(String message) {
        super(message);
    }
}
