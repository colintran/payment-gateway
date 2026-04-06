package com.checkout.payment.gateway.repository.mapper;

import com.checkout.payment.gateway.core.model.PaymentBom;
import com.checkout.payment.gateway.core.utils.MaskingUtils;
import com.checkout.payment.gateway.repository.model.PaymentEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface PaymentEntityMapper {

  // entity.cardNumberLastFour (already 4 digits) maps back into bom.cardNumber
  @Mapping(target = "cardNumber", source = "cardNumberLastFour")
  @Mapping(target = "cvv", ignore = true)
  PaymentBom toPaymentBom(PaymentEntity entity);

  @Mapping(target = "cardNumberLastFour", source = "cardNumber", qualifiedByName = "extractLastFour")
  PaymentEntity toPaymentEntity(PaymentBom bom);

  // Use qualifiedByName to avoid mapstruct applying this method to another String - String mapping
  @Named("extractLastFour")
  default String extractLastFour(String cardNumber) {
    return MaskingUtils.extractLastFour(cardNumber);
  }
}
