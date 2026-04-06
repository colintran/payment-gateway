package com.checkout.payment.gateway.core.model;

import com.checkout.payment.gateway.core.enums.PaymentStatus;
import java.util.UUID;
import lombok.Builder;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@Builder(toBuilder = true)
public class PaymentBom {
  private UUID id;
  // On the POST (inbound) path this holds the full PAN as provided by the caller.
  // On the GET (retrieval) path this holds only the last four digits, because the
  // repository stores only cardNumberLastFour and maps it back into this field.
  private String cardNumber;
  private String cvv;
  private Integer expiryMonth;
  private Integer expiryYear;

  // Choosing String for currency as the amount is always integer thanks to usage of minor currency unit,
  // I will use java.util.Currency in BOM if we have logic requiring the decimal places for the currency
  private String currency;
  private Integer amount;
  private PaymentStatus status;
  private String authorizationCode;
}
