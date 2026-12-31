package com.yakmeogeotgae.shared.web;

import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import com.yakmeogeotgae.shared.response.ApiResponse;
import com.yakmeogeotgae.shared.response.ErrorMessage;
import com.yakmeogeotgae.shared.response.ResultType;
import java.util.List;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.logging.LogLevel;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;

@Slf4j
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String ENUM_REASON = "허용하지 않는 값입니다.";

    @ExceptionHandler(CustomException.class)
    ResponseEntity<ApiResponse<Void>> handleCustomException(CustomException ex) {
        ErrorCode errorCode = ex.getErrorCode();
        logByLevel(
            errorCode.getLogLevel(),
            "[GlobalExceptionHandler] 예외 응답 - code=%s, message=%s"
                .formatted(errorCode.name(), ex.getMessage()),
            ex
        );

        return ResponseEntity.status(errorCode.getStatus()).body(ApiResponse.error(errorCode, ex.getData()));
    }

    /**
     * DB의 연결, 잠금, 쿼리를 상한까지 기다렸거나 DB가 교착을 끊었다. 저장된 것이 없어 다시 보내도 된다. 커밋하는 도중에 DB와의 연결이 끊긴 경우에는 저장됐을 수 있다.
     */
    @ExceptionHandler({
        PessimisticLockingFailureException.class,
        QueryTimeoutException.class,
        CannotCreateTransactionException.class,
        DataAccessResourceFailureException.class
    })
    ResponseEntity<ApiResponse<Void>> handleDatabaseUnavailable(Exception ex) {
        ErrorCode errorCode = ErrorCode.DEFAULT_TEMPORARILY_UNAVAILABLE;
        logByLevel(
            errorCode.getLogLevel(),
            "[GlobalExceptionHandler] DB 대기 실패 - type=%s, code=%s"
                .formatted(ex.getClass().getSimpleName(), errorCode.name()),
            ex
        );

        return ResponseEntity.status(errorCode.getStatus()).body(ApiResponse.error(errorCode));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
        ErrorCode errorCode = ErrorCode.DEFAULT_INTERNAL_ERROR;
        logByLevel(errorCode.getLogLevel(), "[GlobalExceptionHandler] 처리되지 않은 예외", ex);

        return ResponseEntity.status(errorCode.getStatus()).body(ApiResponse.error(errorCode));
    }

    /** 객체로 묶은 요청 파라미터의 검증 실패도 같은 예외로 온다. 본문이 아니면 부모의 흐름에 맡겨 형식 오류로 응답한다. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
        MethodArgumentNotValidException ex,
        @NonNull HttpHeaders headers,
        @NonNull HttpStatusCode status,
        @NonNull WebRequest request
    ) {
        if (!ex.getParameter().hasParameterAnnotation(RequestBody.class)) {
            return handleExceptionInternal(ex, null, headers, status, request);
        }

        return handleBodyViolations(ex, ex.getBindingResult().getFieldErrors(), headers, request);
    }

    /** 요청 파라미터에도 검증 어노테이션이 있는 API는 본문의 검증 실패가 이 예외로 온다. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
        HandlerMethodValidationException ex,
        @NonNull HttpHeaders headers,
        @NonNull HttpStatusCode status,
        @NonNull WebRequest request
    ) {
        List<ParameterValidationResult> bodyResults = ex.getParameterValidationResults()
            .stream()
            .filter(result -> result.getMethodParameter().hasParameterAnnotation(RequestBody.class))
            .toList();

        if (bodyResults.isEmpty()) {
            return handleExceptionInternal(ex, null, headers, status, request);
        }

        // 목록 본문의 제약처럼 필드가 없는 실패도 본문의 검증 실패다. 목록에는 필드 오류만 담는다.
        List<FieldError> bodyErrors = bodyResults.stream()
            .filter(ParameterErrors.class::isInstance)
            .map(ParameterErrors.class::cast)
            .map(ParameterErrors::getFieldErrors)
            .flatMap(List::stream)
            .toList();

        return handleBodyViolations(ex, bodyErrors, headers, request);
    }

    /**
     * 요청 본문의 enum 필드에 상수가 아닌 값이 오면 그 필드 하나로 검증 실패를 응답한다. 본문을 읽지 못해 다른 필드의 검증은 실행되지 않는다. 그 밖의 읽기 실패는 형식
     * 오류다.
     */
    @Override
    protected @Nullable ResponseEntity<Object> handleHttpMessageNotReadable(
        @NonNull HttpMessageNotReadableException ex,
        @NonNull HttpHeaders headers,
        @NonNull HttpStatusCode status,
        @NonNull WebRequest request
    ) {
        if (ex.getCause() instanceof MismatchedInputException cause
            && cause.getTargetType() != null
            && cause.getTargetType().isEnum()) {
            FieldError error = new FieldError("request", fieldOf(cause), ENUM_REASON);
            return handleBodyViolations(ex, List.of(error), headers, request);
        }

        return handleExceptionInternal(ex, null, headers, status, request);
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleExceptionInternal(
        @NonNull Exception ex,
        @Nullable Object body,
        @NonNull HttpHeaders headers,
        @NonNull HttpStatusCode statusCode,
        @NonNull WebRequest request
    ) {
        ErrorCode errorCode = codeOf(statusCode);
        logByLevel(
            errorCode.getLogLevel(),
            "[GlobalExceptionHandler] 예외 응답 - type=%s, status=%d, code=%s"
                .formatted(ex.getClass().getSimpleName(), statusCode.value(), errorCode.name()),
            // 프레임워크 예외의 메시지에는 요청이 보낸 값이 들어 있다. 원인을 찾아야 하는 서버 오류에만 예외를 남긴다.
            statusCode.is5xxServerError() ? ex : null
        );
        ApiResponse<Void> response = new ApiResponse<>(
            ResultType.ERROR,
            null,
            new ErrorMessage(statusCode.value(), errorCode.name(), errorCode.getMessage(), null)
        );

        return super.handleExceptionInternal(ex, response, headers, statusCode, request);
    }

    private ResponseEntity<Object> handleBodyViolations(
        Exception ex,
        List<FieldError> fieldErrors,
        HttpHeaders headers,
        WebRequest request
    ) {
        List<FieldViolation> violations = fieldErrors.stream()
            .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
            .toList();
        ErrorCode errorCode = ErrorCode.DEFAULT_VALIDATION_FAILED;
        // 거절한 값은 개인정보일 수 있어 필드 이름만 남긴다.
        logByLevel(
            errorCode.getLogLevel(),
            "[GlobalExceptionHandler] 입력 검증 실패 - code=%s, fields=%s"
                .formatted(errorCode.name(), violations.stream().map(FieldViolation::field).toList()),
            null
        );

        return super.handleExceptionInternal(
            ex,
            ApiResponse.error(errorCode, violations),
            headers,
            errorCode.getStatus(),
            request
        );
    }

    /** 목록의 순번은 이름이 없어 뺀다. */
    private static String fieldOf(MismatchedInputException cause) {
        return cause.getPath()
            .stream()
            .map(JacksonException.Reference::getPropertyName)
            .filter(name -> name != null)
            .collect(Collectors.joining("."));
    }

    private ErrorCode codeOf(HttpStatusCode status) {
        return switch (status.value()) {
            case 404 -> ErrorCode.DEFAULT_NOT_FOUND;
            case 405 -> ErrorCode.DEFAULT_METHOD_NOT_ALLOWED;
            case 415 -> ErrorCode.DEFAULT_UNSUPPORTED_MEDIA_TYPE;
            default -> status.is5xxServerError()
                ? ErrorCode.DEFAULT_INTERNAL_ERROR
                : ErrorCode.DEFAULT_MALFORMED_REQUEST;
        };
    }

    private void logByLevel(LogLevel level, String message, @Nullable Exception ex) {
        switch (level) {
            case ERROR -> log.error(message, ex);
            case WARN -> log.warn(message, ex);
            default -> log.info(message, ex);
        }
    }

}
