package ge.kiu.library.exception;

/** Thrown when a requested resource does not exist -> HTTP 404. The text comes from messages*.properties. */
public class ResourceNotFoundException extends LocalizedException {

    public ResourceNotFoundException(String messageKey, Object... args) {
        super(messageKey, args);
    }
}
