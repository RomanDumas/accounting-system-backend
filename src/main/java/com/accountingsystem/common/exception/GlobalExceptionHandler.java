package com.accountingsystem.common.exception;

import com.accountingsystem.pos.dto.PosDtos.ReceiptDto;
import com.accountingsystem.pos.dto.PosMapper;
import com.accountingsystem.pos.service.ProblematicReceiptsException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

/**
 * Translates domain and validation exceptions into consistent JSON error responses.
 */
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final PosMapper posMapper;

    @ExceptionHandler(ProblematicReceiptsException.class)
    public ResponseEntity<ProblematicReceiptsApiError> handleProblematicReceipts(ProblematicReceiptsException ex) {
        List<ReceiptDto> items = ex.getProblematicReceipts().stream()
                .map(posMapper::toReceiptDto)
                .toList();
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ProblematicReceiptsApiError(
                        HttpStatus.CONFLICT.value(),
                        "PROBLEM_RECEIPTS_FOUND",
                        ex.getMessage(),
                        LocalDateTime.now(),
                        items
                ));
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<ApiError> handleNotFound(NoSuchElementException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleBadRequest(IllegalArgumentException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiError> handleConflict(IllegalStateException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleForbidden(AccessDeniedException ex) {
        return build(HttpStatus.FORBIDDEN, "Недостатньо прав доступу для виконання операції");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return build(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGeneric(Exception ex) {
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage());
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(new ApiError(status.value(), status.getReasonPhrase(), message, LocalDateTime.now()));
    }

    public record ApiError(int status, String error, String message, LocalDateTime timestamp) {
    }

    public record ProblematicReceiptsApiError(
            int status,
            String error,
            String message,
            LocalDateTime timestamp,
            List<ReceiptDto> problematicReceipts
    ) {
    }
}
