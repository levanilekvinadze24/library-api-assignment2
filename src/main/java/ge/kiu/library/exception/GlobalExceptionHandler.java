package ge.kiu.library.exception;

import ge.kiu.library.dto.ErrorResponse;
import ge.kiu.library.service.LocalizedMessageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Centralized exception handling: converts exceptions thrown anywhere in the REST layer into a
 * consistent JSON error body with the right HTTP status code, in the client's language, e.g.
 * <pre>
 * Accept-Language: ka  ->  { "status": 404, "error": "ვერ მოიძებნა", "message": "წიგნი ვერ მოიძებნა (id: 99)", ... }
 * Accept-Language: en  ->  { "status": 404, "error": "Not Found", "message": "Book not found with id: 99", ... }
 * </pre>
 * Every handled error is also logged (in English): 4xx as WARN, 5xx as ERROR with the stack trace.
 * Request bodies and field values are never logged, only field names, so no personal data or
 * passwords reach the log files. 401 from the security filters uses the same format
 * (JsonAuthenticationEntryPoint).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** e-mail addresses in messages (e.g. duplicate author e-mail) are masked in the log: ***@library.ge */
    private static final Pattern EMAIL_LOCAL_PART = Pattern.compile("[\\w.+-]+@");

    private final LocalizedMessageService messages;

    // Constructor injection
    public GlobalExceptionHandler(LocalizedMessageService messages) {
        this.messages = messages;
    }

    // ---------- 400: validation ----------

    /** @Valid failed on a @RequestBody (MethodArgumentNotValidException) or @ModelAttribute (BindException). */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ErrorResponse> handleBindException(BindException ex, HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            // Constraint messages were already translated by the validator (see I18nConfig).
            // A binding failure (e.g. price=abc in a form) only has Spring's technical English text.
            String message = fieldError.isBindingFailure()
                    ? messages.get("validation.type.invalid")
                    : fieldError.getDefaultMessage();
            errors.putIfAbsent(fieldError.getField(), message);
        }
        ex.getBindingResult().getGlobalErrors()
                .forEach(error -> errors.putIfAbsent(error.getObjectName(), error.getDefaultMessage()));
        return validationError(request, errors);
    }

    /** Constraint annotations on @RequestParam / @PathVariable (e.g. @Min on "percent"). */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException ex,
                                                                HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> {
            String name = result.getMethodParameter().getParameterName();
            result.getResolvableErrors()
                    .forEach(error -> errors.putIfAbsent(name == null ? "parameter" : name, error.getDefaultMessage()));
        });
        return validationError(request, errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex,
                                                                   HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getConstraintViolations()
                .forEach(v -> errors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));
        return validationError(request, errors);
    }

    // ---------- application exceptions (message key + arguments) ----------

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(InvalidRequestException ex, HttpServletRequest request) {
        return localized(HttpStatus.BAD_REQUEST, ex, request);
    }

    /** A rejected file is the client's mistake (400); an I/O failure (it has a cause) is a server error (500). */
    @ExceptionHandler(FileStorageException.class)
    public ResponseEntity<ErrorResponse> handleFileStorage(FileStorageException ex, HttpServletRequest request) {
        if (ex.getCause() == null) {
            return localized(HttpStatus.BAD_REQUEST, ex, request);
        }
        log.error("File storage failed on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, messages.get(ex.getMessageKey(), ex.getArgs()), request, null);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return localized(HttpStatus.NOT_FOUND, ex, request);
    }

    @ExceptionHandler({DuplicateResourceException.class, BusinessRuleException.class})
    public ResponseEntity<ErrorResponse> handleConflict(LocalizedException ex, HttpServletRequest request) {
        return localized(HttpStatus.CONFLICT, ex, request);
    }

    // ---------- 400: framework exceptions ----------

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException ex,
                                                                HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, request, "error.param.missing", ex.getParameterName());
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorResponse> handleMissingPart(MissingServletRequestPartException ex,
                                                           HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, request, "error.part.missing", ex.getRequestPartName());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                            HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, request, "error.param.invalid", ex.getName(), String.valueOf(ex.getValue()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex,
                                                              HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, request, "error.request.malformed");
    }

    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ErrorResponse> handlePropertyReference(PropertyReferenceException ex,
                                                                 HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, request, "error.sort.property", ex.getPropertyName());
    }

    // ---------- 404 ----------

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, request, "error.endpoint.notFound");
    }

    // ---------- 401 (thrown inside controllers or services) ----------

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        return error(HttpStatus.UNAUTHORIZED, request, "error.auth.required");
    }

    // ---------- 405 / 406 / 409 / 413 / 415 ----------

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ErrorResponse> handleNotAcceptable(HttpMediaTypeNotAcceptableException ex,
                                                             HttpServletRequest request) {
        return error(HttpStatus.NOT_ACCEPTABLE, request, "error.mediaType.notAcceptable");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex,
                                                                HttpServletRequest request) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, request, "error.method.notAllowed", ex.getMethod());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex,
                                                             HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, request, "error.dataIntegrity");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUpload(MaxUploadSizeExceededException ex,
                                                         HttpServletRequest request) {
        return error(HttpStatus.PAYLOAD_TOO_LARGE, request, "error.file.tooLarge");
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ErrorResponse> handleMultipart(MultipartException ex, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, request, "error.multipart");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMediaType(HttpMediaTypeNotSupportedException ex,
                                                         HttpServletRequest request) {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, request, "error.mediaType.unsupported",
                String.valueOf(ex.getContentType()));
    }

    // ---------- 500 ----------

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, messages.get("error.unexpected"), request, null);
    }

    // ---------- helpers ----------

    private ResponseEntity<ErrorResponse> localized(HttpStatus status, LocalizedException ex, HttpServletRequest request) {
        return error(status, request, ex.getMessageKey(), ex.getArgs());
    }

    private ResponseEntity<ErrorResponse> error(HttpStatus status, HttpServletRequest request,
                                                String messageKey, Object... args) {
        String logMessage = EMAIL_LOCAL_PART.matcher(messages.forLog(messageKey, args)).replaceAll("***@");
        log.warn("{} {} -> {} {}", request.getMethod(), request.getRequestURI(), status.value(), logMessage);
        return build(status, messages.get(messageKey, args), request, null);
    }

    private ResponseEntity<ErrorResponse> validationError(HttpServletRequest request, Map<String, String> errors) {
        // only the names of the invalid fields are logged, never the submitted values
        log.warn("{} {} -> 400 validation failed for fields {}", request.getMethod(), request.getRequestURI(),
                errors.keySet());
        return build(HttpStatus.BAD_REQUEST, messages.get("error.validation"), request, errors);
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String message,
                                                HttpServletRequest request, Map<String, String> errors) {
        ErrorResponse body = new ErrorResponse(
                LocalDateTime.now(),
                status.value(),
                messages.get("http." + status.value()),
                message,
                request.getRequestURI(),
                errors
        );
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(body);
    }
}
