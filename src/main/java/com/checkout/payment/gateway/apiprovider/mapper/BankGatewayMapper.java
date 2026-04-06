package com.checkout.payment.gateway.apiprovider.mapper;

import com.checkout.payment.gateway.core.enums.PaymentStatus;
import com.checkout.payment.gateway.core.model.PaymentBom;
import com.checkout.payment.gateway.apiprovider.model.BankRequest;
import com.checkout.payment.gateway.apiprovider.model.BankResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface BankGatewayMapper {

  @Mapping(target = "expiryDate", source = ".", qualifiedByName = "formatExpiryDate")
  BankRequest toBankRequest(PaymentBom bom);

  @Mapping(target = "status", source = "authorized", qualifiedByName = "toPaymentStatus")
  @Mapping(target = "id", ignore = true)
  @Mapping(target = "cardNumber", ignore = true)
  @Mapping(target = "cvv", ignore = true)
  @Mapping(target = "expiryMonth", ignore = true)
  @Mapping(target = "expiryYear", ignore = true)
  @Mapping(target = "currency", ignore = true)
  @Mapping(target = "amount", ignore = true)
  void enrichFromBankResponse(@MappingTarget PaymentBom bom, BankResponse response);

  @Named("formatExpiryDate")
  default String formatExpiryDate(PaymentBom bom) {
    return String.format("%02d/%d", bom.getExpiryMonth(), bom.getExpiryYear());
  }

  @Named("toPaymentStatus")
  default PaymentStatus toPaymentStatus(boolean authorized) {
    return authorized ? PaymentStatus.AUTHORIZED : PaymentStatus.DECLINED;
  }
}
