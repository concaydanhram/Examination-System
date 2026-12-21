package com.testnexus.common.exception;

public class UserAlreadyLoggedInException extends RuntimeException {

    public UserAlreadyLoggedInException(String message) {
        super(message);
    }
}