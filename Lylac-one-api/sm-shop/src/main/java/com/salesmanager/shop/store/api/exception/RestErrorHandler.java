package com.salesmanager.shop.store.api.exception;

import java.util.Optional;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;

import com.salesmanager.core.business.exception.ServiceException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@ControllerAdvice({"com.salesmanager.shop.store.api"})
public class RestErrorHandler {
  
    private static final Logger log = LoggerFactory.getLogger(RestErrorHandler.class);
    private static final String UNEXPECTED = "Something went wrong. Please try again.";

    /**
     * Anything without its own handler. A request Spring rejects keeps its 4xx status; everything
     * else is a 500 with a fixed text. Exception messages can carry SQL and class names, so they
     * go to the log and not to the caller (system audit BE-4).
     */
    @RequestMapping(produces = "application/json")
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorEntity> handleUnexpected(Exception exception) {
        if (exception instanceof MethodArgumentNotValidException invalid) {
            String fields = invalid.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
            return clientError(HttpStatus.BAD_REQUEST, fields.isEmpty() ? "The request is not valid" : fields, exception);
        }
        if (exception instanceof HttpMessageNotReadableException) {
            // the parser's message can quote what a visitor typed, such as a health detail: only its kind is logged
            Throwable cause = exception.getCause() != null ? exception.getCause() : exception;
            log.warn("The request body could not be read ({})", cause.getClass().getSimpleName());
            return response(HttpStatus.BAD_REQUEST, "400", "The request body could not be read");
        }
        if (exception instanceof TypeMismatchException mismatch) {
            return clientError(HttpStatus.BAD_REQUEST, "Invalid value for " + mismatch.getPropertyName(), exception);
        }
        if (exception instanceof ErrorResponse response) {
            HttpStatusCode status = response.getStatusCode();
            if (status.is4xxClientError()) {
                return clientError(status, response.getBody().getDetail(), exception);
            }
        }
        if (exception instanceof AccessDeniedException) {
            return clientError(HttpStatus.FORBIDDEN, "Not allowed", exception);
        }
        if (exception instanceof AuthenticationException) {
            return clientError(HttpStatus.UNAUTHORIZED, "Not authorized", exception);
        }
        String reason = businessReason(exception);
        if (reason != null) {
            return clientError(HttpStatus.BAD_REQUEST, reason, exception);
        }
        if (isDataError(exception)) {
            return clientError(HttpStatus.BAD_REQUEST, "A value is too long or not in the expected format", exception);
        }
        log.error(exception.getMessage(), exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "500", UNEXPECTED);
    }

    /**
     * The database refused a value the caller sent (SQL state class 22: too long for its column,
     * out of range, wrong format). That is the caller's mistake, not a server failure (QA-BUG-010).
     */
    private static boolean isDataError(Throwable exception) {
        for (Throwable t = exception; t != null && t != t.getCause(); t = t.getCause()) {
            if (t instanceof org.hibernate.exception.DataException) {
                return true;
            }
        }
        return false;
    }

    /** A {@link GenericRuntimeException} with no handler of its own: its code is the status. */
    @RequestMapping(produces = "application/json")
    @ExceptionHandler(GenericRuntimeException.class)
    public ResponseEntity<ErrorEntity> handleGeneric(GenericRuntimeException exception) {
        HttpStatus status = statusOf(exception.getErrorCode());
        String message = exception.getErrorMessage() != null ? exception.getErrorMessage() : businessReason(exception);
        if (status == null || message == null) {
            log.error(exception.getMessage(), exception);
            return response(HttpStatus.INTERNAL_SERVER_ERROR, "500", UNEXPECTED);
        }
        log.warn(message, exception);
        return response(status, exception.getErrorCode(), message);
    }

    /**
     * Generic exception serviceException handler
     */
    @RequestMapping(produces = "application/json")
    @ExceptionHandler(ServiceRuntimeException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public @ResponseBody ErrorEntity handleServiceException(ServiceRuntimeException exception) {
        log.error(exception.getErrorMessage(), exception);
        String reason = businessReason(exception.getCause());
        String message = exception.getErrorMessage();
        if (message == null) {
            message = reason != null ? reason : "The request could not be completed";
            reason = null;
        }
        return createErrorEntity(exception.getErrorCode() != null ? exception.getErrorCode() : "500", message, reason);
    }

    /** The first message in the cause chain that was written for the caller, or null. */
    private static String businessReason(Throwable exception) {
        for (Throwable t = exception; t != null && t != t.getCause(); t = t.getCause()) {
            if (t instanceof ServiceException service
                && (service.getExceptionType() == ServiceException.EXCEPTION_VALIDATION
                    || service.getExceptionType() == ServiceException.EXCEPTION_INVENTORY_MISMATCH)) {
                return service.getMessage();
            }
            if (t instanceof GenericRuntimeException generic && generic.getErrorMessage() != null) {
                return generic.getErrorMessage();
            }
        }
        return null;
    }

    /** No code means the caller sent something wrong; 506 is {@link ConstraintException}. */
    private static HttpStatus statusOf(String errorCode) {
        if (errorCode == null) {
            return HttpStatus.BAD_REQUEST;
        }
        if ("506".equals(errorCode)) {
            return HttpStatus.CONFLICT;
        }
        HttpStatus status = NumberUtils.isDigits(errorCode) ? HttpStatus.resolve(NumberUtils.toInt(errorCode)) : null;
        return status != null && status.is4xxClientError() ? status : null;
    }

    private ResponseEntity<ErrorEntity> clientError(HttpStatusCode status, String message, Exception exception) {
        log.warn(exception.getMessage(), exception);
        return response(status, String.valueOf(status.value()), message);
    }

    private ResponseEntity<ErrorEntity> response(HttpStatusCode status, String errorCode, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
            .body(createErrorEntity(errorCode, message, null));
    }


    @RequestMapping(produces = "application/json")
    @ExceptionHandler(ConversionRuntimeException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public @ResponseBody ErrorEntity handleServiceException(ConversionRuntimeException exception) {
        log.error(exception.getErrorMessage(), exception);
        ErrorEntity errorEntity = createErrorEntity(exception.getErrorCode(), exception.getErrorMessage(),
            exception.getLocalizedMessage());
        return errorEntity;
    }

    @RequestMapping(produces = "application/json")
    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public @ResponseBody ErrorEntity handleServiceException(ResourceNotFoundException exception) {
        log.error(exception.getErrorMessage(), exception);

        ErrorEntity errorEntity = createErrorEntity(exception.getErrorCode(), exception.getErrorMessage(),
                exception.getLocalizedMessage());
        return errorEntity;
    }
    
    @RequestMapping(produces = "application/json")
    @ExceptionHandler(UnauthorizedException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public @ResponseBody ErrorEntity handleServiceException(UnauthorizedException exception) {
        log.error(exception.getErrorMessage(), exception);

        ErrorEntity errorEntity = createErrorEntity(exception.getErrorCode(), exception.getErrorMessage(),
                exception.getLocalizedMessage());
        return errorEntity;
    }

    @RequestMapping(produces = "application/json")
    @ExceptionHandler(RestApiException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public @ResponseBody ErrorEntity handleRestApiException(RestApiException exception) {
        log.error(exception.getErrorMessage(), exception);

        ErrorEntity errorEntity = createErrorEntity(exception.getErrorCode(), exception.getErrorMessage(),
                exception.getLocalizedMessage());
        return errorEntity;
    }

    /** A review or article step the rules refuse (storefront plan R4, R5): the status follows the reason, the code names it. */
    @RequestMapping(produces = "application/json")
    @ExceptionHandler(com.salesmanager.core.business.exception.StorefrontRuleException.class)
    public ResponseEntity<ErrorEntity> handleStorefrontRule(com.salesmanager.core.business.exception.StorefrontRuleException exception) {
        log.warn(exception.getMessage());
        HttpStatus status = switch (exception.getReason()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case TOO_MANY -> HttpStatus.TOO_MANY_REQUESTS;
            default -> HttpStatus.BAD_REQUEST;
        };
        return response(status, exception.getErrorCode(), exception.getMessage());
    }

    @RequestMapping(produces = "application/json")
    @ExceptionHandler(ConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public @ResponseBody ErrorEntity handleConflict(ConflictException exception) {
        log.warn(exception.getErrorMessage());
        return createErrorEntity(exception.getErrorCode(), exception.getErrorMessage(), null);
    }

    @RequestMapping(produces = "application/json")
    @ExceptionHandler(ForbiddenException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public @ResponseBody ErrorEntity handleForbidden(ForbiddenException exception) {
        log.warn(exception.getErrorMessage());
        return createErrorEntity(exception.getErrorCode(), exception.getErrorMessage(), null);
    }

    private ErrorEntity createErrorEntity(String errorCode, String message, String detailMessage) {
        ErrorEntity errorEntity = new ErrorEntity();
        Optional.ofNullable(errorCode)
                .ifPresent(errorEntity::setErrorCode);

        String resultMessage = (message != null && detailMessage !=null)  ? new StringBuilder().append(message).append(", ").append(detailMessage).toString() : detailMessage;
        if(StringUtils.isBlank(resultMessage)) {
        	resultMessage = message;
        }
        Optional.ofNullable(resultMessage)
                .ifPresent(errorEntity::setMessage);
        return errorEntity;
    }
}
