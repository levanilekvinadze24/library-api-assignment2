package ge.kiu.library.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import java.util.List;
import java.util.Locale;

/**
 * Decides the language of every response (bean name "localeResolver" is the one Spring MVC uses).
 *
 * <ol>
 *   <li>?lang=en / ?lang=ka query parameter (handy in a browser or Swagger UI)</li>
 *   <li>Accept-Language header (standard for REST clients), e.g. "en-US,en;q=0.9"</li>
 *   <li>otherwise Georgian, the primary language; unsupported languages also fall back to Georgian</li>
 * </ol>
 */
@Component("localeResolver")
public class LanguageLocaleResolver extends AcceptHeaderLocaleResolver {

    public static final Locale GEORGIAN = Locale.of("ka");
    public static final List<Locale> SUPPORTED_LOCALES = List.of(GEORGIAN, Locale.ENGLISH);

    public LanguageLocaleResolver() {
        setSupportedLocales(SUPPORTED_LOCALES);
        setDefaultLocale(GEORGIAN);
    }

    @Override
    public Locale resolveLocale(HttpServletRequest request) {
        String lang = request.getParameter("lang");
        if (StringUtils.hasText(lang)) {
            String language = Locale.forLanguageTag(lang.trim()).getLanguage();
            return SUPPORTED_LOCALES.stream()
                    .filter(locale -> locale.getLanguage().equals(language))
                    .findFirst()
                    .orElse(GEORGIAN);
        }
        return super.resolveLocale(request);
    }
}
