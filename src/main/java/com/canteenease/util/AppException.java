package com.canteenease.util;

/**
 * Application-level runtime exception carrying an HTTP status code
 * so services can report validation, authorization, or state errors cleanly.
 */
public class AppException extends RuntimeException {

    private final int statusCode;

    public AppException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
