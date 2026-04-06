package com.checkout.payment.gateway.controller.model;

import com.checkout.payment.gateway.core.utils.MaskingUtils;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PostPaymentRequest {

  @JsonProperty("card_number")
  @NotBlank
  @Pattern(regexp = "\\d{14,19}", message = "Card number must be 14-19 numeric characters")
  private String cardNumber;

  @JsonProperty("expiry_month")
  @NotNull
  @Min(value = 1, message = "Expiry month must be between 1 and 12")
  @Max(value = 12, message = "Expiry month must be between 1 and 12")
  private Integer expiryMonth;

  @JsonProperty("expiry_year")
  @NotNull
  @Min(value = 1, message = "Expiry year must be greater than 0")
  private Integer expiryYear;

  @NotBlank
  @Pattern(regexp = "[a-zA-Z]{3}", message = "Currency must be a 3-letter alphabetic code")
  private String currency;

  @NotNull
  @Min(value = 1, message = "Amount must be greater than 0")
  private Integer amount;

  @NotBlank
  @Pattern(regexp = "\\d{3,4}", message = "CVV must be 3-4 numeric characters")
  private String cvv;

  // PCIDSS compliance: Mask card number and CVV in any display method
  @Override
  public String toString() {
    return "PostPaymentRequest{" +
        "cardNumber=" + MaskingUtils.maskCardNumber(cardNumber) +
        ", expiryMonth=" + expiryMonth +
        ", expiryYear=" + expiryYear +
        ", currency='" + currency + '\'' +
        ", amount=" + amount +
        ", cvv=" + MaskingUtils.maskCvv(cvv) +
        '}';
  }
}
