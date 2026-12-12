package com.onlinebanking.exception;

/**
 * Thrown when client input or business state is invalid for an operation.
 */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
