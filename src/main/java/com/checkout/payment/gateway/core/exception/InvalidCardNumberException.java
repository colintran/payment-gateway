package com.checkout.payment.gateway.core.exception;

/**
 * Thrown when a card number is structurally invalid and last-four-digit extraction is impossible
 * (e.g. null or fewer than 4 digits). Signals a data-integrity problem rather than a client
 * input error, so it maps to HTTP 500 in the exception handler.
 */
public class InvalidCardNumberException extends GenericException {

  public InvalidCardNumberException(String message) {
    super(message);
  }
}
