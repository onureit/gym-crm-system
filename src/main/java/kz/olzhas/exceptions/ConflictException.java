package kz.olzhas.exceptions;

/** The request is valid but clashes with the current state, e.g. activating an already active user. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
