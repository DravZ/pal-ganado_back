package com.palavaca.back.config;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Convierte las excepciones de las rutas públicas en respuestas JSON con un mensaje legible.
 * Sin este advice, un error en {@code /api/v1/registrations} se redirigía a {@code /error},
 * que exigía sesión y devolvía un 401 sin cuerpo al usuario anónimo.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatus(ResponseStatusException exception) {
        HttpStatusCode status = exception.getStatusCode();
        String reason = exception.getReason();
        String message = reason == null || reason.isBlank() ? defaultMessage(status) : reason;
        return response(status, errorCode(status), message, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> details = new LinkedHashMap<>();
        for (FieldError fieldError : exception.getBindingResult().getFieldErrors()) {
            String field = fieldError.getField();
            String message = fieldError.getDefaultMessage() == null
                    ? "Valor inválido" : fieldError.getDefaultMessage();
            details.putIfAbsent(field, message);
        }
        String message = details.values().stream().findFirst()
                .orElse("Revisa los datos enviados.");
        return response(HttpStatus.BAD_REQUEST, "validation_error", message, details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadableBody(HttpMessageNotReadableException exception) {
        return response(HttpStatus.BAD_REQUEST, "invalid_body",
                "El cuerpo de la solicitud no es un JSON válido.", null);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Map<String, Object>> handleMissingParameter(
            MissingServletRequestParameterException exception) {
        return response(HttpStatus.BAD_REQUEST, "missing_parameter",
                "Falta el parámetro obligatorio '" + exception.getParameterName() + "'.", null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataConflict(DataIntegrityViolationException exception) {
        return response(HttpStatus.CONFLICT, "conflict",
                "El registro entraría en conflicto con datos existentes.", null);
    }

    private ResponseEntity<Map<String, Object>> response(
            HttpStatusCode status,
            String code,
            String message,
            Map<String, String> details) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        if (details != null && !details.isEmpty()) {
            error.put("details", details);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", error);
        // "message" en la raíz mantiene compatibilidad con clientes que no leen "error.message".
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }

    private String errorCode(HttpStatusCode status) {
        if (status.isSameCodeAs(HttpStatus.BAD_REQUEST)) return "bad_request";
        if (status.isSameCodeAs(HttpStatus.UNAUTHORIZED)) return "unauthorized";
        if (status.isSameCodeAs(HttpStatus.FORBIDDEN)) return "forbidden";
        if (status.isSameCodeAs(HttpStatus.NOT_FOUND)) return "not_found";
        if (status.isSameCodeAs(HttpStatus.CONFLICT)) return "conflict";
        if (status.isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) return "rate_limited";
        return "request_failed";
    }

    private String defaultMessage(HttpStatusCode status) {
        if (status.isSameCodeAs(HttpStatus.BAD_REQUEST)) return "Revisa los datos enviados.";
        if (status.isSameCodeAs(HttpStatus.UNAUTHORIZED)) return "Inicia sesión para continuar.";
        if (status.isSameCodeAs(HttpStatus.FORBIDDEN)) return "No tienes permiso para esta operación.";
        if (status.isSameCodeAs(HttpStatus.NOT_FOUND)) return "No se encontró el recurso solicitado.";
        if (status.isSameCodeAs(HttpStatus.CONFLICT)) return "El registro entraría en conflicto con datos existentes.";
        if (status.isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) {
            return "Demasiadas solicitudes. Intenta nuevamente más tarde.";
        }
        return "La solicitud no pudo completarse.";
    }
}
