package ge.kiu.library.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Logs one line per HTTP request: method, path, status and duration, e.g.
 * <pre>INFO [3f2a9c1d] [user] RequestLoggingFilter - POST /api/authors -> 201 (35 ms)</pre>
 *
 * A request id is put into the MDC so every log line of the same request can be found together
 * (it is also returned in the X-Request-Id response header).
 * Safe by design: the query string, request body and Authorization header are NOT logged.
 * Runs before the Spring Security filters, so 401 responses are logged as well.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestLoggingFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String MDC_REQUEST_ID = "requestId";
    public static final String MDC_USER = "user";

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        long start = System.currentTimeMillis();
        String requestId = requestId(request);
        MDC.put(MDC_REQUEST_ID, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);
        try {
            chain.doFilter(request, response);
        } finally {
            long duration = System.currentTimeMillis() - start;
            String path = request.getRequestURI();
            if (path.startsWith("/api/")) {
                log.info("{} {} -> {} ({} ms)", request.getMethod(), path, response.getStatus(), duration);
            } else {
                // Swagger UI, images, h2-console ... are less interesting
                log.debug("{} {} -> {} ({} ms)", request.getMethod(), path, response.getStatus(), duration);
            }
            MDC.remove(MDC_USER);
            MDC.remove(MDC_REQUEST_ID);
        }
    }

    /** Reuses a client supplied X-Request-Id only if it is short and harmless (no log injection). */
    private static String requestId(HttpServletRequest request) {
        String header = request.getHeader(REQUEST_ID_HEADER);
        if (header != null && SAFE_ID.matcher(header).matches()) {
            return header;
        }
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
