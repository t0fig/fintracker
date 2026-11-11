package me.t0fig.fintracker.controller;

import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.exception.WrongFilePasswordException;
import me.t0fig.fintracker.model.dto.ErrorDTO;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
public class ExceptionHandlerAdvise {

  @ExceptionHandler
  ResponseEntity<ErrorDTO> handleIllegalArgumentException(IllegalArgumentException e) {
    int status = HttpStatus.BAD_REQUEST.value();
    return ResponseEntity.status(status).body(new ErrorDTO(status, e.getMessage()));
  }

  @ExceptionHandler
  ResponseEntity<ErrorDTO> handleNotFoundException(NotFoundException e) {
    int status = HttpStatus.NOT_FOUND.value();
    return ResponseEntity.status(status).body(new ErrorDTO(status, e.getMessage()));
  }

  @ExceptionHandler
  ResponseEntity<ErrorDTO> handleWrongFilePasswordException(WrongFilePasswordException e) {
    int status = HttpStatus.BAD_REQUEST.value();
    return ResponseEntity.status(status).body(new ErrorDTO(status, e.getMessage()));
  }

  @ExceptionHandler
  ResponseEntity<ErrorDTO> handleGeneralException(Exception e) {
    int status = HttpStatus.INTERNAL_SERVER_ERROR.value();
    return ResponseEntity.status(status)
        .body(
            new ErrorDTO(
                status, e.getMessage() == null ? "Unexpected error occurred!" : e.getMessage()));
  }
}
