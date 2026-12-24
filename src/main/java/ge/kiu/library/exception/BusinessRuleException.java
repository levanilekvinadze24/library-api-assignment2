package ge.kiu.library.exception;

/** Thrown when an operation would break a business rule (e.g. deleting an author who has books) -> HTTP 409. The text comes from messages*.properties. */
public class BusinessRuleException extends LocalizedException {

    public BusinessRuleException(String messageKey, Object... args) {
        super(messageKey, args);
    }
}
