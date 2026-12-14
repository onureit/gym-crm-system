package kz.olzhas.exceptions;

/** A requested trainee, trainer, user or training type does not exist. */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
