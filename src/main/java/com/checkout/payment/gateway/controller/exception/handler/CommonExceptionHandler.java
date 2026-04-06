package com.checkout.payment.gateway.controller.exception.handler;

import com.checkout.payment.gateway.controller.model.ErrorResponse;
import java.util.stream.Collectors;

import com.checkout.payment.gateway.apiprovider.exception.BankAdapterException;
import com.checkout.payment.gateway.core.exception.GenericException;
import com.checkout.payment.gateway.core.exception.InvalidCardNumberException;
import com.checkout.payment.gateway.controller.exception.InvalidRequestException;
import com.checkout.payment.gateway.core.exception.PaymentNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@ControllerAdvice
public class CommonExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(CommonExceptionHandler.class);

  @ExceptionHandler(PaymentNotFoundException.class)
  public ResponseEntity<ErrorResponse> handlePaymentNotFoundException(PaymentNotFoundException ex) {
    LOG.error("Exception happened", ex);
    return new ResponseEntity<>(new ErrorResponse(ex.getMessage()),
        HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(InvalidRequestException.class)
  public ResponseEntity<ErrorResponse> handleInvalidRequestException(InvalidRequestException ex) {
    LOG.error("Invalid request", ex);
    return new ResponseEntity<>(new ErrorResponse("Rejected - Bad request: " + ex.getMessage()),
        HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(BankAdapterException.class)
  public ResponseEntity<ErrorResponse> handleBankAdapterException(BankAdapterException ex) {
    LOG.error("Bank adapter error", ex);
    return new ResponseEntity<>(new ErrorResponse("Payment processing unavailable"),
        HttpStatus.BAD_GATEWAY);
  }

  // We return hints on what is wrong with the request, so that client can fix it and retry
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException ex) {
    LOG.error("Validation failed", ex);
    String message = ex.getBindingResult().getFieldErrors().stream()
        .map(error -> error.getField() + ": " + error.getDefaultMessage()) // just hints, no sensitive data
        .collect(Collectors.joining(", "));
    return new ResponseEntity<>(new ErrorResponse("Rejected - Bad request: " + message),
        HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex) {
    LOG.error("Malformed request body", ex);
    return new ResponseEntity<>(new ErrorResponse("Rejected - Bad request: " + ex.getMostSpecificCause().getMessage()),
        HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatchException(
      MethodArgumentTypeMismatchException ex) {
    String message = String.format("Invalid value '%s' for parameter '%s'", ex.getValue(), ex.getName());
    LOG.error(message, ex);
    return new ResponseEntity<>(
        new ErrorResponse("Rejected - Bad request: " + message),
        HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(InvalidCardNumberException.class)
  public ResponseEntity<ErrorResponse> handleInvalidCardNumberException(InvalidCardNumberException ex) {
    LOG.error("Exception happened", ex);
    return new ResponseEntity<>(new ErrorResponse("Internal Server Error"),
        HttpStatus.INTERNAL_SERVER_ERROR);
  }

  // This is default handler for any unexpected exceptions, which could be very technical and not suitable for end users,
  // so we return generic message instead of exception message
  @ExceptionHandler(GenericException.class)
  public ResponseEntity<ErrorResponse> handleGenericException(GenericException ex) {
    LOG.error("Exception happened", ex);
    return new ResponseEntity<>(new ErrorResponse("Internal Server Error"),
        HttpStatus.INTERNAL_SERVER_ERROR);
  }

}
