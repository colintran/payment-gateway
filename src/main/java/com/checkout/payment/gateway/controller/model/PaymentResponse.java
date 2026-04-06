package com.checkout.payment.gateway.controller.model;

import com.checkout.payment.gateway.core.enums.PaymentStatus;
import java.util.UUID;
import lombok.Data;

@Data
public class PaymentResponse {
  private UUID id;
  private PaymentStatus status;
  private String cardNumberLastFour;
  private int expiryMonth;
  private int expiryYear;
  private String currency;
  private int amount;
}
