package com.checkout.payment.gateway.unit_test.controller.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.checkout.payment.gateway.controller.model.PaymentResponse;
import com.checkout.payment.gateway.core.enums.PaymentStatus;
import com.checkout.payment.gateway.core.exception.InvalidCardNumberException;
import com.checkout.payment.gateway.controller.mapper.PaymentGatewayControllerMapper;
import com.checkout.payment.gateway.core.model.PaymentBom;
import com.checkout.payment.gateway.controller.model.PostPaymentRequest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PaymentGatewayControllerMapperTest {

  @Autowired
  private PaymentGatewayControllerMapper controllerMapper;

  @Test
  void toPaymentBom_fromPostPaymentRequest_mapsAllFields() {
    PostPaymentRequest request = PostPaymentRequest.builder()
        .cardNumber("2222405343248877")
        .expiryMonth(6)
        .expiryYear(2027)
        .currency("USD")
        .amount(250)
        .cvv("123")
        .build();

    PaymentBom bom = controllerMapper.toPaymentBom(request);

    assertThat(bom.getCardNumber()).isEqualTo("2222405343248877");
    assertThat(bom.getExpiryMonth()).isEqualTo(6);
    assertThat(bom.getExpiryYear()).isEqualTo(2027);
    assertThat(bom.getCurrency()).isEqualTo("USD");
    assertThat(bom.getAmount()).isEqualTo(250);
    assertThat(bom.getCvv()).isEqualTo("123");
    // id, status and authorizationCode are intentionally ignored on inbound mapping
    assertThat(bom.getId()).isNull();
    assertThat(bom.getStatus()).isNull();
    assertThat(bom.getAuthorizationCode()).isNull();
  }

  @Test
  void toPaymentResponse_fromPaymentBom_mapsAllFieldsAndMasksCardNumber() {
    UUID id = UUID.randomUUID();
    PaymentBom bom = PaymentBom.builder()
        .id(id)
        .cardNumber("2222405343248877")
        .expiryMonth(6)
        .expiryYear(2027)
        .currency("USD")
        .amount(250)
        .status(PaymentStatus.AUTHORIZED)
        .authorizationCode("f0a9b2c3-d4e5-6789-abcd-ef0123456789")
        .build();

    PaymentResponse response = controllerMapper.toPaymentResponse(bom);

    assertThat(response.getId()).isEqualTo(id);
    assertThat(response.getCardNumberLastFour()).isEqualTo("8877");
    assertThat(response.getExpiryMonth()).isEqualTo(6);
    assertThat(response.getExpiryYear()).isEqualTo(2027);
    assertThat(response.getCurrency()).isEqualTo("USD");
    assertThat(response.getAmount()).isEqualTo(250);
    assertThat(response.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
  }

  @Test
  void toPaymentResponse_cardNumberAlreadyFourDigits_returnsItself() {
    // On the GET path bom.cardNumber is already the 4-digit value retrieved from the entity.
    // extractLastFour of a 4-char string returns the same string.
    PaymentBom bom = PaymentBom.builder()
        .id(UUID.randomUUID())
        .cardNumber("8877")
        .expiryMonth(6)
        .expiryYear(2027)
        .currency("USD")
        .amount(100)
        .status(PaymentStatus.AUTHORIZED)
        .build();

    PaymentResponse response = controllerMapper.toPaymentResponse(bom);

    assertThat(response.getCardNumberLastFour()).isEqualTo("8877");
  }

  @Test
  void toPaymentResponse_cardNumberNull_throwsInvalidCardNumberException() {
    PaymentBom bom = PaymentBom.builder()
        .id(UUID.randomUUID())
        .cardNumber(null)
        .expiryMonth(6)
        .expiryYear(2027)
        .currency("USD")
        .amount(100)
        .status(PaymentStatus.AUTHORIZED)
        .build();

    assertThatThrownBy(() -> controllerMapper.toPaymentResponse(bom))
        .isInstanceOf(InvalidCardNumberException.class)
        .hasMessageContaining("Invalid card number");
  }

  @Test
  void toPaymentResponse_cardNumberShorterThanFour_throwsInvalidCardNumberException() {
    PaymentBom bom = PaymentBom.builder()
        .id(UUID.randomUUID())
        .cardNumber("123")
        .expiryMonth(6)
        .expiryYear(2027)
        .currency("USD")
        .amount(100)
        .status(PaymentStatus.AUTHORIZED)
        .build();

    assertThatThrownBy(() -> controllerMapper.toPaymentResponse(bom))
        .isInstanceOf(InvalidCardNumberException.class)
        .hasMessageContaining("Invalid card number");
  }

}
