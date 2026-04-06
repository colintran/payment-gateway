package com.checkout.payment.gateway.controller.exception;

import com.checkout.payment.gateway.core.exception.GenericException;

public class InvalidRequestException extends GenericException {
  public InvalidRequestException(String message) {
    super(message);
  }
}

