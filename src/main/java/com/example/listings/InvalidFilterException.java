package com.example.listings;

// A query parameter that is valid on its own but not together with another one,
// e.g. ?minRent=2000&maxRent=1000. ApiErrorHandler turns it into a 400 under the parameter's name.
public class InvalidFilterException extends RuntimeException {

    private final String parameter;

    public InvalidFilterException(String parameter, String message) {
        super(message);
        this.parameter = parameter;
    }

    public String getParameter() {
        return parameter;
    }
}
