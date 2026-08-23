package com.danielwetan.common.error;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RequiredArgsConstructor
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private final List<ConstraintErrorMapper> constraintMappers;

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ProblemDetail> handleBusiness(BusinessException exception) {
        ProblemDetail problem = ProblemDetails.of(exception.getErrorCode(), exception.getMessage());
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleIntegrityViolation(DataIntegrityViolationException exception) {
        String cause = Optional.ofNullable(exception.getMostSpecificCause().getMessage()).orElse("");
        ErrorCode code = constraintMappers.stream()
                .map(mapper -> mapper.map(cause))
                .flatMap(Optional::stream)
                .findFirst()
                .orElse(CommonErrorCode.INTERNAL_ERROR);
        if (code == CommonErrorCode.INTERNAL_ERROR) {
            log.error("Unmapped constraint violation", exception);
        }
        ProblemDetail problem = ProblemDetails.of(code, code.getMessage());
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception exception, HttpServletRequest request) {
        if (exception instanceof ErrorResponseException handled) {
            throw handled;
        }
        log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), exception);
        ProblemDetail problem = ProblemDetails.of(CommonErrorCode.INTERNAL_ERROR,
                CommonErrorCode.INTERNAL_ERROR.getMessage());
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        String detail = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        ProblemDetail problem = ProblemDetails.of(CommonErrorCode.VALIDATION_FAILED,
                detail.isBlank() ? CommonErrorCode.VALIDATION_FAILED.getMessage() : detail);
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body,
                                                          HttpHeaders headers,
                                                          HttpStatusCode statusCode,
                                                          WebRequest request) {
        if (body instanceof ProblemDetail problem && statusCode.is4xxClientError()) {
            problem.setProperty("code", CommonErrorCode.MALFORMED_REQUEST.name());
            String traceId = MDC.get("traceId");
            if (traceId != null) {
                problem.setProperty("traceId", traceId);
            }
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }
}
