package ge.kiu.library.exception;

/** Thrown when a unique value (email, ISBN, category name) already exists -> HTTP 409. The text comes from messages*.properties. */
public class DuplicateResourceException extends LocalizedException {

    public DuplicateResourceException(String messageKey, Object... args) {
        super(messageKey, args);
    }
}
