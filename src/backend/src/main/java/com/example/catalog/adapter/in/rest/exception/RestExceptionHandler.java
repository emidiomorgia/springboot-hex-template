package com.example.catalog.adapter.in.rest.exception;

import com.example.catalog.adapter.in.rest.response.ErrorResponse;
import com.example.catalog.adapter.in.rest.response.ValidationErrorResponse;
import com.example.catalog.adapter.in.rest.response.ValidationErrorResponse.Violation;
import com.example.catalog.application.exception.InsightsTimeoutException;
import com.example.catalog.domain.exception.DuplicateSkuException;
import com.example.catalog.domain.exception.DuplicateSupplierCodeException;
import com.example.catalog.domain.exception.ProductNotFoundException;
import com.example.catalog.domain.exception.SupplierNotFoundException;
import com.example.catalog.domain.reservation.exception.DuplicateStockItemException;
import com.example.catalog.domain.reservation.exception.ReservationNotFoundException;
import com.example.catalog.domain.reservation.exception.StockItemNotFoundException;
import com.example.catalog.domain.shared.ConcurrentUpdateException;
import com.example.catalog.domain.shared.DomainException;
import com.example.catalog.domain.shared.DomainRuleViolationException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

/** Traduzione delle eccezioni applicative e di validazione in risposte HTTP. */
@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleNotFound(ProductNotFoundException e, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", e.getMessage(), request);
    }

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleDuplicateSku(DuplicateSkuException e, HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "DUPLICATE_SKU", e.getMessage(), request);
    }

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleSupplierNotFound(SupplierNotFoundException e, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, "SUPPLIER_NOT_FOUND", e.getMessage(), request);
    }

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleDuplicateSupplierCode(DuplicateSupplierCodeException e,
                                                                     HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "DUPLICATE_SUPPLIER_CODE", e.getMessage(), request);
    }

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleInsightsTimeout(InsightsTimeoutException e, HttpServletRequest request) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "INSIGHTS_TIMEOUT", e.getMessage(), request);
    }

    // ------------------------------------------------------------- DDD + CQS

    @ExceptionHandler({ReservationNotFoundException.class, StockItemNotFoundException.class})
    public ResponseEntity<ErrorResponse> handleReservationNotFound(DomainException e, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, e.getCode(), e.getMessage(), request);
    }

    @ExceptionHandler({DuplicateStockItemException.class, ConcurrentUpdateException.class})
    public ResponseEntity<ErrorResponse> handleReservationConflict(DomainException e, HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, e.getCode(), e.getMessage(), request);
    }

    /** Request corretta ma contraria a una regola di dominio. */
    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleRuleViolation(DomainRuleViolationException e, HttpServletRequest request) {
        return error(HttpStatus.UNPROCESSABLE_CONTENT, e.getCode(), e.getMessage(), request);
    }

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException e, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", e.getMessage(), request);
    }

    // ------------------------------------------------ request non leggibile

    /** Body assente o JSON malformato. Il dettaglio del parser resta fuori dalla risposta. */
    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException e,
                                                              HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "Request body missing or malformed", request);
    }

    /** Path param di tipo sbagliato, es. /products/abc. */
    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e,
                                                            HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "Invalid value for '" + e.getName() + "'", request);
    }

    // ------------------------------------------------------ Bean Validation

    /** Vincoli violati nel body o nella querystring. */
    @ExceptionHandler
    public ResponseEntity<ValidationErrorResponse> handleInvalidObject(MethodArgumentNotValidException e) {
        return violations(e.getBindingResult().getFieldErrors().stream().map(RestExceptionHandler::violation));
    }

    /** Come sopra, quando il metodo del controller ha vincoli anche su altri parametri (es. {@code @Positive id}). */
    @ExceptionHandler
    public ResponseEntity<ValidationErrorResponse> handleInvalidParameters(HandlerMethodValidationException e) {
        return violations(e.getParameterValidationResults().stream().flatMap(RestExceptionHandler::violations));
    }

    private static Stream<Violation> violations(ParameterValidationResult result) {
        if (result instanceof ParameterErrors errors) {
            return errors.getFieldErrors().stream().map(RestExceptionHandler::violation);
        }
        String parameter = result.getMethodParameter().getParameterName();
        return result.getResolvableErrors().stream()
                .map(MessageSourceResolvable::getDefaultMessage)
                .map(message -> new Violation(parameter, message));
    }

    private static Violation violation(FieldError error) {
        // Conversione fallita (es. ?page=abc): il messaggio di default espone classi Java
        String message = error.isBindingFailure() ? "invalid value" : error.getDefaultMessage();
        return new Violation(error.getField(), message);
    }

    // --------------------------------------------------------------- support

    private static ResponseEntity<ValidationErrorResponse> violations(Stream<Violation> violations) {
        List<Violation> list = violations.toList();
        int status = HttpStatus.BAD_REQUEST.value();
        return ResponseEntity.status(status).body(new ValidationErrorResponse("Constraint Violation", status, list));
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, String code, String message,
                                                       HttpServletRequest request) {
        return ResponseEntity.status(status)
                .body(new ErrorResponse(status.value(), code, message, request.getRequestURI(), Instant.now()));
    }
}
