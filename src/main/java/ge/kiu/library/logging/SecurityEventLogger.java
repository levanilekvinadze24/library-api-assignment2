package ge.kiu.library.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

/**
 * Writes Spring Security authentication events to the log.
 * Only the username and the kind of failure are logged; the password (credentials) never is.
 */
@Component
public class SecurityEventLogger {

    private static final Logger log = LoggerFactory.getLogger(SecurityEventLogger.class);

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        String username = safe(event.getAuthentication().getName());
        MDC.put(RequestLoggingFilter.MDC_USER, username); // following log lines of this request show the user
        log.debug("Authentication succeeded for user '{}'", username);
    }

    @EventListener
    public void onFailure(AbstractAuthenticationFailureEvent event) {
        log.warn("Authentication failed for user '{}': {}",
                safe(event.getAuthentication().getName()),
                event.getException().getClass().getSimpleName());
    }

    /** Usernames come from the client: strip line breaks and limit the length (log injection). */
    static String safe(String value) {
        if (value == null) {
            return "unknown";
        }
        String cleaned = value.replaceAll("[\\r\\n\\t]", "_");
        return cleaned.length() > 50 ? cleaned.substring(0, 50) + "..." : cleaned;
    }
}
