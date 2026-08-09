package com.ringflow.web;

import com.ringflow.identity.api.UnauthenticatedException;
import com.ringflow.identity.api.ForbiddenOperationException;
import com.ringflow.bom.api.BomConflictException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler(UnauthenticatedException.class)
    ResponseEntity<ApiProblem> unauthenticated(UnauthenticatedException exception, HttpServletRequest request) {
        return problem(
                request, HttpStatus.UNAUTHORIZED, "IAM_UNAUTHENTICATED", "Authentication required",
                exception.getMessage(), ApiProblem.RecoveryAction.SIGN_IN, List.of());
    }

    @ExceptionHandler(ForbiddenOperationException.class)
    ResponseEntity<ApiProblem> forbidden(ForbiddenOperationException exception, HttpServletRequest request) {
        return problem(
                request, HttpStatus.FORBIDDEN, exception.code(), "Operation forbidden",
                exception.getMessage(), ApiProblem.RecoveryAction.REQUEST_ACCESS, List.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiProblem> apiRouteNotFound(NoResourceFoundException exception, HttpServletRequest request) {
        return problem(
                request, HttpStatus.NOT_FOUND, "API_ROUTE_NOT_FOUND", "API route not found",
                "The requested API route is not available", ApiProblem.RecoveryAction.NONE, List.of());
    }

    @ExceptionHandler(BomConflictException.class)
    ResponseEntity<ApiProblem> bomConflict(BomConflictException exception, HttpServletRequest request) {
        var status = exception.code().endsWith("NOT_FOUND") ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT;
        return problem(
                request, status, exception.code(), "BOM operation failed",
                exception.getMessage(), ApiProblem.RecoveryAction.REVIEW_DIFF, List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiProblem> invalidBody(MethodArgumentNotValidException exception, HttpServletRequest request) {
        var fields = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiProblem.FieldError(
                        error.getField(), "INVALID_FIELD", "validation." + error.getField()))
                .toList();
        return problem(
                request, HttpStatus.UNPROCESSABLE_ENTITY, "REQUEST_VALIDATION_FAILED", "Validation failed",
                "One or more request fields are invalid", ApiProblem.RecoveryAction.NONE, fields);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiProblem> invalidArgument(IllegalArgumentException exception, HttpServletRequest request) {
        return problem(
                request, HttpStatus.UNPROCESSABLE_ENTITY, "REQUEST_VALIDATION_FAILED", "Validation failed",
                exception.getMessage(), ApiProblem.RecoveryAction.NONE, List.of());
    }

    private ResponseEntity<ApiProblem> problem(
            HttpServletRequest request,
            HttpStatus status,
            String code,
            String title,
            String detail,
            ApiProblem.RecoveryAction recoveryAction,
            List<ApiProblem.FieldError> fieldErrors) {
        var body = new ApiProblem(
                URI.create("/problems/" + code.toLowerCase()),
                title,
                status.value(),
                detail,
                code,
                code.toLowerCase(),
                fieldErrors,
                recoveryAction,
                correlationId(request));
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }

    private UUID correlationId(HttpServletRequest request) {
        var value = request.getAttribute(CorrelationIdFilter.ATTRIBUTE);
        return value instanceof UUID id ? id : UUID.randomUUID();
    }
}
