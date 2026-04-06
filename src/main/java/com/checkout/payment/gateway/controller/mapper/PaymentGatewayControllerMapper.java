package com.checkout.payment.gateway.controller.mapper;

import com.checkout.payment.gateway.controller.model.PaymentResponse;
import com.checkout.payment.gateway.core.model.PaymentBom;
import com.checkout.payment.gateway.controller.model.PostPaymentRequest;
import com.checkout.payment.gateway.core.utils.MaskingUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface PaymentGatewayControllerMapper {

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "status", ignore = true)
  @Mapping(target = "authorizationCode", ignore = true)
  PaymentBom toPaymentBom(PostPaymentRequest request);

  // bom.cardNumber holds the full PAN on the POST path and the last-four on the GET path
  // extractLastFour is safe in both cases: a 4-char value returns itself, a full PAN returns the suffix.
  @Mapping(target = "cardNumberLastFour", source = "cardNumber", qualifiedByName = "extractLastFour")
  PaymentResponse toPaymentResponse(PaymentBom bom);

  // Use qualifiedByName to avoid mapstruct applying this method to another String - String mapping
  @Named("extractLastFour")
  default String extractLastFour(String cardNumber) {
    return MaskingUtils.extractLastFour(cardNumber);
  }
}
