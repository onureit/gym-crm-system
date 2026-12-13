package kz.olzhas.exceptions;

/** The caller is authenticated but not allowed to perform the operation. */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
