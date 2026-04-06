package com.checkout.payment.gateway.apiprovider.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class BankRequest {
  @JsonProperty("card_number")
  private String cardNumber;

  @JsonProperty("expiry_date")
  private String expiryDate;
  private String cvv;
  private String currency;
  private int amount;
}
