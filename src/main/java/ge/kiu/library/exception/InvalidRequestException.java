package ge.kiu.library.exception;

/** Thrown for invalid request parameters (e.g. unsupported sort field) -> HTTP 400. The text comes from messages*.properties. */
public class InvalidRequestException extends LocalizedException {

    public InvalidRequestException(String messageKey, Object... args) {
        super(messageKey, args);
    }
}
