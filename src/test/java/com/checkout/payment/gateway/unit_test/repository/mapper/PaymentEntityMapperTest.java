package com.checkout.payment.gateway.unit_test.repository.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.checkout.payment.gateway.core.enums.PaymentStatus;
import com.checkout.payment.gateway.core.exception.InvalidCardNumberException;
import com.checkout.payment.gateway.repository.mapper.PaymentEntityMapper;
import com.checkout.payment.gateway.core.model.PaymentBom;
import com.checkout.payment.gateway.repository.model.PaymentEntity;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PaymentEntityMapperTest {

  @Autowired
  private PaymentEntityMapper paymentEntityMapper;

  @Test
  void toPaymentBom_fromPaymentEntity_mapsAllFields() {
    UUID id = UUID.randomUUID();
    PaymentEntity entity = PaymentEntity.builder()
        .id(id)
        .cardNumberLastFour("8877")
        .expiryMonth(6)
        .expiryYear(2027)
        .currency("USD")
        .amount(250)
        .status(PaymentStatus.AUTHORIZED)
        .authorizationCode("f0a9b2c3-d4e5-6789-abcd-ef0123456789")
        .build();

    PaymentBom bom = paymentEntityMapper.toPaymentBom(entity);

    assertThat(bom.getId()).isEqualTo(id);
    // cardNumberLastFour from the entity is mapped back into bom.cardNumber
    assertThat(bom.getCardNumber()).isEqualTo("8877");
    assertThat(bom.getExpiryMonth()).isEqualTo(6);
    assertThat(bom.getExpiryYear()).isEqualTo(2027);
    assertThat(bom.getCurrency()).isEqualTo("USD");
    assertThat(bom.getAmount()).isEqualTo(250);
    assertThat(bom.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
    assertThat(bom.getAuthorizationCode()).isEqualTo("f0a9b2c3-d4e5-6789-abcd-ef0123456789");
    // cvv is intentionally never stored in the entity
    assertThat(bom.getCvv()).isNull();
  }

  @Test
  void toPaymentEntity_fromPaymentBom_storesOnlyLastFourDigits() {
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

    PaymentEntity entity = paymentEntityMapper.toPaymentEntity(bom);

    assertThat(entity.getId()).isEqualTo(id);
    // Full PAN must NOT be stored — only the last four digits
    assertThat(entity.getCardNumberLastFour()).isEqualTo("8877");
    assertThat(entity.getExpiryMonth()).isEqualTo(6);
    assertThat(entity.getExpiryYear()).isEqualTo(2027);
    assertThat(entity.getCurrency()).isEqualTo("USD");
    assertThat(entity.getAmount()).isEqualTo(250);
    assertThat(entity.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
    assertThat(entity.getAuthorizationCode()).isEqualTo("f0a9b2c3-d4e5-6789-abcd-ef0123456789");
  }

  @Test
  void toPaymentEntity_cardNumberNull_throwsInvalidCardNumberException() {
    PaymentBom bom = PaymentBom.builder()
        .id(UUID.randomUUID())
        .cardNumber(null)
        .currency("USD")
        .amount(100)
        .build();

    assertThatThrownBy(() -> paymentEntityMapper.toPaymentEntity(bom))
        .isInstanceOf(InvalidCardNumberException.class)
        .hasMessageContaining("Invalid card number");
  }

  @Test
  void toPaymentEntity_cardNumberShorterThanFour_throwsInvalidCardNumberException() {
    PaymentBom bom = PaymentBom.builder()
        .id(UUID.randomUUID())
        .cardNumber("123")
        .currency("USD")
        .amount(100)
        .build();

    assertThatThrownBy(() -> paymentEntityMapper.toPaymentEntity(bom))
        .isInstanceOf(InvalidCardNumberException.class)
        .hasMessageContaining("Invalid card number");
  }
}
