package com.checkout.payment.gateway.apiprovider.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class BankResponse {
  private boolean authorized;

  @JsonProperty("authorization_code")
  private String authorizationCode;
}
