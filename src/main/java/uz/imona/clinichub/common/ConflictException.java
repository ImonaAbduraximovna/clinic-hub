package uz.imona.clinichub.common;

/** The request is valid but clashes with existing data (double booking, duplicate phone). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
