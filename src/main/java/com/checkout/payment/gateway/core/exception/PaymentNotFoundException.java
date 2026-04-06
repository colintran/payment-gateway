package com.checkout.payment.gateway.core.exception;

public class PaymentNotFoundException extends GenericException{
  public PaymentNotFoundException(String message) {
    super(message);
  }
}
