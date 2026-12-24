package ge.kiu.library.exception;

import java.util.Arrays;

/**
 * Base class of the application's exceptions. Instead of a fixed English text it carries a
 * message key from messages*.properties plus its arguments; GlobalExceptionHandler translates
 * the key into the client's language (Georgian by default, English on request).
 */
public abstract class LocalizedException extends RuntimeException {

    private final String messageKey;
    private final Object[] args;

    protected LocalizedException(String messageKey, Object... args) {
        super(messageKey);
        this.messageKey = messageKey;
        this.args = normalize(args);
    }

    protected LocalizedException(Throwable cause, String messageKey, Object... args) {
        super(messageKey, cause);
        this.messageKey = messageKey;
        this.args = normalize(args);
    }

    public String getMessageKey() {
        return messageKey;
    }

    public Object[] getArgs() {
        return args.clone();
    }

    /** Numbers are passed as text so MessageFormat does not print ids as "99,999". */
    private static Object[] normalize(Object[] args) {
        if (args == null) {
            return new Object[0];
        }
        return Arrays.stream(args)
                .map(arg -> arg instanceof Number ? String.valueOf(arg) : arg)
                .toArray();
    }
}
