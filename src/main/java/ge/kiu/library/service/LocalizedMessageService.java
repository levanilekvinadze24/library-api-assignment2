package ge.kiu.library.service;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Reads texts from messages*.properties.
 * get(...)    -> language of the current request (Accept-Language / ?lang=, default Georgian)
 * forLog(...) -> always English, so the log files stay in one language
 */
@Service
public class LocalizedMessageService {

    private final MessageSource messageSource;

    // Constructor injection
    public LocalizedMessageService(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    public String get(String key, Object... args) {
        return inLocale(LocaleContextHolder.getLocale(), key, args);
    }

    public String inLocale(Locale locale, String key, Object... args) {
        return messageSource.getMessage(key, args, key, locale);
    }

    public String forLog(String key, Object... args) {
        return inLocale(Locale.ENGLISH, key, args);
    }

    public Locale currentLocale() {
        return LocaleContextHolder.getLocale();
    }
}
