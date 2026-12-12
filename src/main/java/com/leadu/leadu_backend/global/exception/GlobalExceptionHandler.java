package com.leadu.leadu_backend.global.exception;

import com.leadu.leadu_backend.global.response.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 비즈니스 예외 처리
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(
            BusinessException e
    ) {
        ErrorCode errorCode = e.getErrorCode();

        return ResponseEntity
                .status(errorCode.getStatus())
                .body(new ErrorResponse(errorCode.name(), e.getMessage()));
    }

    // 잘못된 요청 처리
    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ErrorResponse> handleInvalidRequest() {
        ErrorCode errorCode = ErrorCode.INVALID_REQUEST;

        return ResponseEntity
                .status(errorCode.getStatus())
                .body(new ErrorResponse(
                        errorCode.name(), errorCode.getMessage()
                ));
    }

    // 예상하지 못한 예외 처리
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpectedException(
            Exception e
    ) throws Exception {

        // 인증·인가 예외는 Spring Security에 위임
        if (e instanceof AuthenticationException || e instanceof AccessDeniedException) {
            throw e;
        }

        // 별도로 정의하지 않은 Spring MVC 예외의 기본 처리
        if (e instanceof org.springframework.web.ErrorResponse springError) {
            var status = springError.getStatusCode();

            if (status.is5xxServerError()) {
                log.error("Spring MVC exception occurred", e);
            }

            return ResponseEntity
                    .status(status)
                    .headers(springError.getHeaders())
                    .body(new ErrorResponse(
                            "HTTP_" + status.value(),
                            status.is5xxServerError()
                                    ? "서버 내부 오류가 발생했습니다."
                                    : "요청을 처리할 수 없습니다."
                    ));
        }

        // TODO: 별도로 처리하지 않은 예외 중 Spring의 ErrorResponse를
        // 구현하지 않는 예외는 실제 원인과 관계없이 500으로 처리될 수 있음.
        // 기능 개발 및 테스트 과정에서 필요한 예외 처리를 추가할 것.
        log.error("Unexpected exception occurred", e);

        ErrorCode errorCode = ErrorCode.INTERNAL_SERVER_ERROR;

        return ResponseEntity
                .status(errorCode.getStatus())
                .body(new ErrorResponse(
                        errorCode.name(), errorCode.getMessage()
                ));
    }
}