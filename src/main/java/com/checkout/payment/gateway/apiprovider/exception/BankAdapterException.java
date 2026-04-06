package com.checkout.payment.gateway.apiprovider.exception;

import com.checkout.payment.gateway.core.exception.GenericException;

public class BankAdapterException extends GenericException {
  public BankAdapterException(String message) {
    super(message);
  }

  public BankAdapterException(String message, Throwable cause) {
    super(message, cause);
  }
}

