// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.exception;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.util.WebUtils;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.msg.tools.MaxPayloadSizeExceededException;
import com.sconnect.server.common.msg.tools.ScRateLimitsException;
import com.sconnect.server.dao.DaoUtil;
import com.sconnect.server.service.security.exception.AuthMethodNotSupportedException;
import com.sconnect.server.service.security.exception.JwtExpiredTokenException;
import com.sconnect.server.service.security.exception.UserPasswordExpiredException;
import com.sconnect.server.service.security.exception.UserPasswordNotValidException;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Controller
@RestControllerAdvice
public class SconnectErrorResponseHandler extends ResponseEntityExceptionHandler implements AccessDeniedHandler, ErrorController {

    private static final Map<HttpStatus, SconnectErrorCode> statusToErrorCodeMap = new HashMap<>();

    static {
        statusToErrorCodeMap.put(HttpStatus.BAD_REQUEST, SconnectErrorCode.BAD_REQUEST_PARAMS);
        statusToErrorCodeMap.put(HttpStatus.UNAUTHORIZED, SconnectErrorCode.AUTHENTICATION);
        statusToErrorCodeMap.put(HttpStatus.FORBIDDEN, SconnectErrorCode.PERMISSION_DENIED);
        statusToErrorCodeMap.put(HttpStatus.NOT_FOUND, SconnectErrorCode.ITEM_NOT_FOUND);
        statusToErrorCodeMap.put(HttpStatus.METHOD_NOT_ALLOWED, SconnectErrorCode.BAD_REQUEST_PARAMS);
        statusToErrorCodeMap.put(HttpStatus.NOT_ACCEPTABLE, SconnectErrorCode.BAD_REQUEST_PARAMS);
        statusToErrorCodeMap.put(HttpStatus.UNSUPPORTED_MEDIA_TYPE, SconnectErrorCode.BAD_REQUEST_PARAMS);
        statusToErrorCodeMap.put(HttpStatus.TOO_MANY_REQUESTS, SconnectErrorCode.TOO_MANY_REQUESTS);
        statusToErrorCodeMap.put(HttpStatus.INTERNAL_SERVER_ERROR, SconnectErrorCode.GENERAL);
        statusToErrorCodeMap.put(HttpStatus.SERVICE_UNAVAILABLE, SconnectErrorCode.GENERAL);
    }

    private static final Map<SconnectErrorCode, HttpStatus> errorCodeToStatusMap = new HashMap<>();

    static {
        errorCodeToStatusMap.put(SconnectErrorCode.GENERAL, HttpStatus.INTERNAL_SERVER_ERROR);
        errorCodeToStatusMap.put(SconnectErrorCode.AUTHENTICATION, HttpStatus.UNAUTHORIZED);
        errorCodeToStatusMap.put(SconnectErrorCode.JWT_TOKEN_EXPIRED, HttpStatus.UNAUTHORIZED);
        errorCodeToStatusMap.put(SconnectErrorCode.CREDENTIALS_EXPIRED, HttpStatus.UNAUTHORIZED);
        errorCodeToStatusMap.put(SconnectErrorCode.PERMISSION_DENIED, HttpStatus.FORBIDDEN);
        errorCodeToStatusMap.put(SconnectErrorCode.INVALID_ARGUMENTS, HttpStatus.BAD_REQUEST);
        errorCodeToStatusMap.put(SconnectErrorCode.BAD_REQUEST_PARAMS, HttpStatus.BAD_REQUEST);
        errorCodeToStatusMap.put(SconnectErrorCode.ITEM_NOT_FOUND, HttpStatus.NOT_FOUND);
        errorCodeToStatusMap.put(SconnectErrorCode.TOO_MANY_REQUESTS, HttpStatus.TOO_MANY_REQUESTS);
        errorCodeToStatusMap.put(SconnectErrorCode.TOO_MANY_UPDATES, HttpStatus.TOO_MANY_REQUESTS);
        errorCodeToStatusMap.put(SconnectErrorCode.SUBSCRIPTION_VIOLATION, HttpStatus.FORBIDDEN);
        errorCodeToStatusMap.put(SconnectErrorCode.ENTITIES_LIMIT_EXCEEDED, HttpStatus.FORBIDDEN);
        errorCodeToStatusMap.put(SconnectErrorCode.VERSION_CONFLICT, HttpStatus.CONFLICT);
        errorCodeToStatusMap.put(SconnectErrorCode.SETUP_INCOMPLETE, HttpStatus.LOCKED);
    }

    private static SconnectErrorCode statusToErrorCode(HttpStatus status) {
        return statusToErrorCodeMap.getOrDefault(status, SconnectErrorCode.GENERAL);
    }

    private static HttpStatus errorCodeToStatus(SconnectErrorCode errorCode) {
        return errorCodeToStatusMap.getOrDefault(errorCode, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @RequestMapping("/error")
    public ResponseEntity<Object> handleError(HttpServletRequest request) {
        HttpStatus httpStatus = Optional.ofNullable(request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE))
                .map(status -> HttpStatus.resolve(Integer.parseInt(status.toString())))
                .orElse(HttpStatus.INTERNAL_SERVER_ERROR);
        String errorMessage = Optional.ofNullable(request.getAttribute(RequestDispatcher.ERROR_EXCEPTION))
                .map(e -> (ExceptionUtils.getMessage((Throwable) e)))
                .orElse(httpStatus.getReasonPhrase());
        return new ResponseEntity<>(SconnectErrorResponse.of(errorMessage, statusToErrorCode(httpStatus), httpStatus), httpStatus);
    }

    @Override
    @ExceptionHandler(AccessDeniedException.class)
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException,
            ServletException {
        if (!response.isCommitted()) {
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setStatus(HttpStatus.FORBIDDEN.value());
            JacksonUtil.writeValue(response.getWriter(),
                    SconnectErrorResponse.of("You don't have permission to perform this operation!",
                            SconnectErrorCode.PERMISSION_DENIED, HttpStatus.FORBIDDEN));
        }
    }

    @ExceptionHandler(Exception.class)
    public void handle(Exception exception, HttpServletResponse response) {
        log.debug("Processing exception {}", exception.getMessage(), exception);
        if (!response.isCommitted()) {
            try {
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);

                if (exception instanceof SconnectException sconnectException) {
                    if (sconnectException.getErrorCode() == SconnectErrorCode.DATABASE) {
                        handleDatabaseException(sconnectException.getCause(), response);
                    } else if (sconnectException.getErrorCode() == SconnectErrorCode.ENTITIES_LIMIT_EXCEEDED) {
                        if (sconnectException.getCause() instanceof EntitiesLimitExceededException entitiesLimitExceededException) {
                            handleEntitiesLimitExceededException(entitiesLimitExceededException, response);
                        } else {
                            handleEntitiesLimitExceededException(sconnectException, response);
                        }
                    } else {
                        handleSconnectException(sconnectException, response);
                    }
                } else if (exception instanceof SystemSetupIncompleteException systemSetupIncompleteException) {
                    handleSystemSetupIncompleteException(systemSetupIncompleteException, response);
                } else if (exception instanceof SconnectRuntimeException sconnectRuntimeException) {
                    handleSconnectRuntimeException(sconnectRuntimeException, response);
                } else if (exception instanceof ScRateLimitsException rateLimitsException) {
                    handleRateLimitException(response, rateLimitsException);
                } else if (exception instanceof AccessDeniedException) {
                    handleAccessDeniedException(response);
                } else if (exception instanceof AuthenticationException authenticationException) {
                    handleAuthenticationException(authenticationException, response);
                } else if (exception instanceof MaxPayloadSizeExceededException maxPayloadSizeExceededException) {
                    handleMaxPayloadSizeExceededException(response, maxPayloadSizeExceededException);
                } else if (exception instanceof DataAccessException || exception instanceof PersistenceException) {
                    handleDatabaseException(exception, response);
                } else {
                    response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
                    JacksonUtil.writeValue(response.getWriter(), SconnectErrorResponse.of(exception.getMessage(),
                            SconnectErrorCode.GENERAL, HttpStatus.INTERNAL_SERVER_ERROR));
                }
            } catch (IOException e) {
                log.error("Can't handle exception", e);
            }
        }
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, @Nullable Object body,
            HttpHeaders headers, HttpStatusCode statusCode,
            WebRequest request) {
        if (HttpStatus.INTERNAL_SERVER_ERROR.equals(statusCode)) {
            request.setAttribute(WebUtils.ERROR_EXCEPTION_ATTRIBUTE, ex, WebRequest.SCOPE_REQUEST);
        }
        SconnectErrorCode errorCode = statusToErrorCode((HttpStatus) statusCode);
        return new ResponseEntity<>(SconnectErrorResponse.of(ex.getMessage(), errorCode, (HttpStatus) statusCode), headers, statusCode);
    }

    private void handleSconnectException(SconnectException sconnectException, HttpServletResponse response) throws IOException {
        SconnectErrorCode errorCode = sconnectException.getErrorCode();
        HttpStatus status = errorCodeToStatus(errorCode);
        response.setStatus(status.value());
        JacksonUtil.writeValue(response.getWriter(), SconnectErrorResponse.of(sconnectException.getMessage(), errorCode, status));
    }

    private void handleSconnectRuntimeException(SconnectRuntimeException sconnectRuntimeException, HttpServletResponse response) throws IOException {
        SconnectErrorCode errorCode = sconnectRuntimeException.getErrorCode();
        HttpStatus status = errorCodeToStatus(errorCode);
        response.setStatus(status.value());
        JacksonUtil.writeValue(response.getWriter(), SconnectErrorResponse.of(sconnectRuntimeException.getMessage(), errorCode, status));
    }

    private void handleSystemSetupIncompleteException(SystemSetupIncompleteException exception, HttpServletResponse response) throws IOException {
        writeResponse(SconnectSetupIncompleteResponse.of(exception.getMessage(), exception.getSetupState(),
                errorCodeToStatus(SconnectErrorCode.SETUP_INCOMPLETE)), response);
    }

    private void handleRateLimitException(HttpServletResponse response, ScRateLimitsException exception) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        String message = "Too many requests for current " + exception.getEntityType().name().toLowerCase() + "!";
        JacksonUtil.writeValue(response.getWriter(),
                SconnectErrorResponse.of(message,
                        SconnectErrorCode.TOO_MANY_REQUESTS, HttpStatus.TOO_MANY_REQUESTS));
    }

    private void handleMaxPayloadSizeExceededException(HttpServletResponse response, MaxPayloadSizeExceededException exception) throws IOException {
        response.setStatus(HttpStatus.PAYLOAD_TOO_LARGE.value());
        JacksonUtil.writeValue(response.getWriter(),
                SconnectErrorResponse.of(exception.getMessage(),
                        SconnectErrorCode.BAD_REQUEST_PARAMS, HttpStatus.PAYLOAD_TOO_LARGE));
    }

    private void handleDatabaseException(Throwable databaseException, HttpServletResponse response) throws IOException {
        SconnectErrorResponse errorResponse;
        ConstraintViolationException constraintViolationException = DaoUtil.extractConstraintViolation(databaseException);
        if (constraintViolationException != null) {
            log.debug("Constraint violation: {}", ExceptionUtils.getRootCauseMessage(databaseException));
            String constraintName = constraintViolationException.getConstraintName();
            String userMessage;
            if (constraintName != null && !constraintName.isEmpty()) {
                userMessage = "Constraint violation: " + constraintName;
            } else {
                userMessage = "Constraint violation";
            }
            errorResponse = SconnectErrorResponse.of(userMessage, SconnectErrorCode.BAD_REQUEST_PARAMS, HttpStatus.BAD_REQUEST);
        } else {
            log.warn("Database error: {} - {}", databaseException.getClass().getSimpleName(), ExceptionUtils.getRootCauseMessage(databaseException));
            errorResponse = SconnectErrorResponse.of("Database error", SconnectErrorCode.DATABASE, HttpStatus.INTERNAL_SERVER_ERROR);
        }
        writeResponse(errorResponse, response);
    }

    private void handleEntitiesLimitExceededException(SconnectException entitiesLimitExceededException, HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        JacksonUtil.writeValue(response.getWriter(),
                JacksonUtil.fromBytes(((HttpClientErrorException) entitiesLimitExceededException.getCause()).getResponseBodyAsByteArray(), Object.class));
    }

    private void handleEntitiesLimitExceededException(EntitiesLimitExceededException entitiesLimitExceededException, HttpServletResponse response) throws IOException {
        EntityType entityType = entitiesLimitExceededException.getEntityType();
        Long limit = entitiesLimitExceededException.getLimit();
        response.setStatus(HttpStatus.FORBIDDEN.value());
        JacksonUtil.writeValue(response.getWriter(),
                SconnectEntitiesLimitExceededResponse.of(entitiesLimitExceededException.getMessage(), entityType, limit));
    }

    private void handleAccessDeniedException(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        JacksonUtil.writeValue(response.getWriter(),
                SconnectErrorResponse.of("You don't have permission to perform this operation!",
                        SconnectErrorCode.PERMISSION_DENIED, HttpStatus.FORBIDDEN));

    }

    private void handleAuthenticationException(AuthenticationException authenticationException, HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        if (authenticationException instanceof BadCredentialsException || authenticationException instanceof UsernameNotFoundException) {
            JacksonUtil.writeValue(response.getWriter(), SconnectErrorResponse.of("Invalid username or password", SconnectErrorCode.AUTHENTICATION, HttpStatus.UNAUTHORIZED));
        } else if (authenticationException instanceof DisabledException) {
            JacksonUtil.writeValue(response.getWriter(), SconnectErrorResponse.of("User account is not active", SconnectErrorCode.AUTHENTICATION, HttpStatus.UNAUTHORIZED));
        } else if (authenticationException instanceof LockedException) {
            JacksonUtil.writeValue(response.getWriter(), SconnectErrorResponse.of("User account is locked due to security policy", SconnectErrorCode.AUTHENTICATION, HttpStatus.UNAUTHORIZED));
        } else if (authenticationException instanceof JwtExpiredTokenException) {
            JacksonUtil.writeValue(response.getWriter(), SconnectErrorResponse.of("Token has expired", SconnectErrorCode.JWT_TOKEN_EXPIRED, HttpStatus.UNAUTHORIZED));
        } else if (authenticationException instanceof AuthMethodNotSupportedException) {
            JacksonUtil.writeValue(response.getWriter(), SconnectErrorResponse.of(authenticationException.getMessage(), SconnectErrorCode.AUTHENTICATION, HttpStatus.UNAUTHORIZED));
        } else if (authenticationException instanceof UserPasswordExpiredException expiredException) {
            String resetToken = expiredException.getResetToken();
            JacksonUtil.writeValue(response.getWriter(), SconnectCredentialsExpiredResponse.of(expiredException.getMessage(), resetToken));
        } else if (authenticationException instanceof UserPasswordNotValidException expiredException) {
            JacksonUtil.writeValue(response.getWriter(), SconnectCredentialsViolationResponse.of(expiredException.getMessage()));
        } else if (authenticationException instanceof CredentialsExpiredException credentialsExpiredException) {
            JacksonUtil.writeValue(response.getWriter(), SconnectCredentialsViolationResponse.of(credentialsExpiredException.getMessage(), SconnectErrorCode.AUTHENTICATION, HttpStatus.UNAUTHORIZED));
        } else {
            JacksonUtil.writeValue(response.getWriter(), SconnectErrorResponse.of("Authentication failed", SconnectErrorCode.AUTHENTICATION, HttpStatus.UNAUTHORIZED));
        }
    }

    // TODO: refactor this class to use this method instead of boilerplate JacksonUtil.writeValue(response.getWriter(), ...
    private void writeResponse(SconnectErrorResponse errorResponse, HttpServletResponse response) throws IOException {
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setStatus(errorResponse.getStatus());
        JacksonUtil.writeValue(response.getWriter(), errorResponse);
    }

}
