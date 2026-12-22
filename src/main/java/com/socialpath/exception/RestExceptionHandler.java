package com.socialpath.exception;

import com.socialpath.dto.response.ApiError;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Maps domain exceptions from REST endpoints (/api, /friends,
 * /comments, /groupMembership) to HTTP statuses with a JSON error body.
 *
 * Highest precedence so that for a request handled by a @RestController this
 * advice is consulted before the page-rendering MvcExceptionHandler.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.socialpath.web.rest")
public class RestExceptionHandler {

    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler(ResourceNotFoundException.class)
    public ApiError handleNotFound(ResourceNotFoundException ex) {
        return new ApiError(ex.getMessage());
    }

    @ResponseStatus(HttpStatus.FORBIDDEN)
    @ExceptionHandler({ForbiddenOperationException.class, UserBannedException.class})
    public ApiError handleForbidden(RuntimeException ex) {
        return new ApiError(ex.getMessage());
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler({IllegalArgumentException.class, InvalidImageException.class})
    public ApiError handleBadRequest(RuntimeException ex) {
        return new ApiError(ex.getMessage());
    }

    /**
     * A body that is not valid JSON, or a parameter of the wrong type.
     * @return a general message: the original one names internal classes
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
        BindException.class, MissingServletRequestParameterException.class})
    public ApiError handleMalformed() {
        return new ApiError("Malformed request");
    }
}
