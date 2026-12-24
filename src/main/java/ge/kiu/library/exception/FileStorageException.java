package ge.kiu.library.exception;

/** Thrown when an uploaded file is invalid or cannot be stored -> HTTP 400. The text comes from messages*.properties. */
public class FileStorageException extends LocalizedException {

    public FileStorageException(String messageKey, Object... args) {
        super(messageKey, args);
    }

    public FileStorageException(Throwable cause, String messageKey, Object... args) {
        super(cause, messageKey, args);
    }
}
