package ge.kiu.library.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import ge.kiu.library.dto.ErrorResponse;
import ge.kiu.library.service.LocalizedMessageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.LocaleResolver;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 401 Unauthorized as JSON, in the client's language. Spring Security calls this when a protected
 * endpoint is requested without (valid) credentials. Security errors happen in filters before any
 * controller runs, so @RestControllerAdvice cannot see them and the locale is not set yet; this class
 * therefore asks the LocaleResolver itself (Accept-Language / ?lang=, default Georgian).
 */
@Component
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Logger log = LoggerFactory.getLogger(JsonAuthenticationEntryPoint.class);

    private final ObjectMapper objectMapper;
    private final LocaleResolver localeResolver;
    private final LocalizedMessageService messages;

    // Constructor injection
    public JsonAuthenticationEntryPoint(ObjectMapper objectMapper, LocaleResolver localeResolver,
                                        LocalizedMessageService messages) {
        this.objectMapper = objectMapper;
        this.localeResolver = localeResolver;
        this.messages = messages;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        // never log the Authorization header or the password, only what was requested
        log.warn("{} {} -> 401 authentication required ({})", request.getMethod(), request.getRequestURI(),
                authException.getClass().getSimpleName());

        Locale locale = localeResolver.resolveLocale(request);
        ErrorResponse body = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.UNAUTHORIZED.value(),
                messages.inLocale(locale, "http.401"),
                messages.inLocale(locale, "error.auth.required"),
                request.getRequestURI(),
                null
        );
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Language", locale.toLanguageTag());
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
