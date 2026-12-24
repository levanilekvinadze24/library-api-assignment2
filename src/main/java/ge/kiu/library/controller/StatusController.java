package ge.kiu.library.controller;

import ge.kiu.library.config.LanguageLocaleResolver;
import ge.kiu.library.service.LocalizedMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Public, localized status message.
 * GET /api/status                          -> Georgian (default)
 * GET /api/status  + Accept-Language: en   -> English
 * GET /api/status?lang=en                  -> English
 */
@RestController
@RequestMapping(value = "/api/status", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Status", description = "Service status in the client's language (i18n demo)")
public class StatusController {

    private final LocalizedMessageService messages;

    // Constructor injection
    public StatusController(LocalizedMessageService messages) {
        this.messages = messages;
    }

    @GetMapping
    @SecurityRequirements // public endpoint: no credentials needed
    @Operation(summary = "Service status; language chosen by Accept-Language or ?lang= (ka default, en)")
    public Map<String, Object> status() {
        Locale locale = messages.currentLocale();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("message", messages.get("status.running"));
        body.put("language", locale.getLanguage());
        body.put("supportedLanguages", LanguageLocaleResolver.SUPPORTED_LOCALES.stream()
                .map(Locale::getLanguage).toList());
        body.put("timestamp", LocalDateTime.now());
        return body;
    }
}
