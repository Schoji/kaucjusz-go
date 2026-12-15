package com.kaucjuszGo.core.exception;

public class InvalidReceiptImageException extends RuntimeException {
    public InvalidReceiptImageException(String message) {
        super(message);
    }

    public InvalidReceiptImageException(String message, Throwable cause) {
        super(message, cause);
    }
}
