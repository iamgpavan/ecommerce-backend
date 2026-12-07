package com.ecommerce.userservice.exceptions;

/** Deliberately generic so callers cannot tell whether the email or the password was wrong. */
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}
