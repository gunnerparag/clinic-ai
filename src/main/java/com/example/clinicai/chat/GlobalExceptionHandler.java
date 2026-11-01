package com.example.clinicai.chat;

import com.example.clinicai.appointments.BookingException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BookingException.class)
    ResponseEntity<Map<String, String>> booking(BookingException e) {
        HttpStatus status = switch (e.getCode()) {
            case "NOT_FOUND", "SLOT_NOT_FOUND" -> HttpStatus.NOT_FOUND;
            case "SLOT_TAKEN", "PROPOSAL_EXPIRED", "LIMIT_REACHED", "TOO_LATE" -> HttpStatus.CONFLICT;
            default -> HttpStatus.BAD_REQUEST;
        };
        return ResponseEntity.status(status).body(Map.of("code", e.getCode(), "message", e.getMessage()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, IllegalArgumentException.class})
    ResponseEntity<Map<String, String>> badRequest(Exception e) {
        return ResponseEntity.badRequest().body(Map.of("code", "INVALID_INPUT", "message", safe(e)));
    }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<Map<String, String>> conflict(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("code", "CONFLICT", "message", safe(e)));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, String>> tooLarge(Exception e) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(Map.of("code", "TOO_LARGE", "message", "file too large"));
    }

    private static String safe(Exception e) {
        return e instanceof MethodArgumentNotValidException ? "request validation failed" : String.valueOf(e.getMessage());
    }
}
