package com.demo.booking.exception;

import com.demo.booking.common.IdempotencyHelper.InProgressException;
import com.demo.booking.common.IdempotencyHelper.MismatchException;
import com.demo.booking.exception.BookingExceptions.DefaillancesFournisseurException;
import com.demo.booking.exception.BookingExceptions.ReservationAnnuleeAvantCreationException;
import com.demo.booking.exception.BookingExceptions.ResourceNotFoundException;
import com.demo.booking.exception.BookingExceptions.ResultatInconnuException;
import com.demo.booking.exception.BookingExceptions.ServiceIndisponibleException;
import com.demo.booking.exception.BookingExceptions.TransitionInterditeException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> notFound(ResourceNotFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "Resource not found", ex.getMessage(), req, null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> noResource(NoResourceFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "Resource not found", "Aucune ressource ne correspond a cette URL", req, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> validation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        Map<String, String> details = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fe -> details.put(fe.getField(), fe.getDefaultMessage()));
        return build(HttpStatus.BAD_REQUEST, "Validation failed", "Echec de la validation des donnees", req, details);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
                       MissingRequestHeaderException.class, ConstraintViolationException.class,
                       IllegalArgumentException.class})
    public ResponseEntity<ProblemDetail> badRequest(Exception ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Bad request", "La requete est invalide", req, null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> methodNotAllowed(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed", "Methode HTTP non supportee", req, null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> unsupportedMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest req) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported media type", "Type de contenu non supporte", req, null);
    }

    @ExceptionHandler({MismatchException.class, TransitionInterditeException.class,
                       ReservationAnnuleeAvantCreationException.class})
    public ResponseEntity<ProblemDetail> unprocessable(RuntimeException ex, HttpServletRequest req) {
        return build(HttpStatus.UNPROCESSABLE_ENTITY, "Business rule rejected", ex.getMessage(), req, null);
    }

    @ExceptionHandler({InProgressException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<ProblemDetail> conflict(RuntimeException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), req, null);
    }

    @ExceptionHandler({DefaillancesFournisseurException.class, ServiceIndisponibleException.class,
                       ResultatInconnuException.class})
    public ResponseEntity<ProblemDetail> unavailable(RuntimeException ex, HttpServletRequest req) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, "Supplier unavailable", ex.getMessage(), req, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> unexpected(Exception ex, HttpServletRequest req) {
        log.error("Unhandled error on {} {} correlationId={}", req.getMethod(), req.getRequestURI(), MDC.get("correlationId"), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", "Une erreur interne est survenue", req, null);
    }

    private ResponseEntity<ProblemDetail> build(HttpStatus status, String title, String detail,
                                                HttpServletRequest req, Map<String, String> details) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setTitle(title);
        body.setInstance(URI.create(req.getRequestURI()));
        body.setProperty("timestamp", java.time.OffsetDateTime.now().toString());
        body.setProperty("path", req.getRequestURI());
        if (details != null && !details.isEmpty()) body.setProperty("details", details);
        String corr = MDC.get("correlationId");
        if (corr != null) body.setProperty("correlationId", corr);
        return ResponseEntity.status(status).body(body);
    }
}
