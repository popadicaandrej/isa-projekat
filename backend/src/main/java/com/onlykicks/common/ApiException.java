package com.onlykicks.common;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final Object current;

    public ApiException(HttpStatus status, String message) {
        this(status, message, null);
    }

    // current: trenutno stanje objekta, vraca se uz 409 kod optimistic locking-a
    public ApiException(HttpStatus status, String message, Object current) {
        super(message);
        this.status = status;
        this.current = current;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public Object getCurrent() {
        return current;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, message);
    }

    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, message);
    }

    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }
}
