package com.example.listings;

import java.util.Map;

// One or more body fields that are wrong, e.g. from a PATCH. ApiErrorHandler turns it into
// the usual 400 {"errors": {...}} with one message per field.
public class InvalidFieldsException extends RuntimeException {

    private final Map<String, String> errors;

    public InvalidFieldsException(Map<String, String> errors) {
        super("Invalid fields: " + errors.keySet());
        this.errors = Map.copyOf(errors);
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
