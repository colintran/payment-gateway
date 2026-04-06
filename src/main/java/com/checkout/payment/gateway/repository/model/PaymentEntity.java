package com.checkout.payment.gateway.repository.model;

import com.checkout.payment.gateway.core.enums.PaymentStatus;
import java.util.UUID;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PaymentEntity {
  private UUID id;
  // Only the last four digits of the card number are stored (PCIDSS compliance — no full PAN at rest).
  // Cvv is never stored in Database, unless there is business justification and it should be encrypted and stored securely as well.
  private String cardNumberLastFour;
  private Integer expiryMonth;
  private Integer expiryYear;
  private String currency;
  private Integer amount;
  private PaymentStatus status;
  private String authorizationCode;
}
