package com.checkout.payment.gateway.unit_test.apiprovider.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.checkout.payment.gateway.core.enums.PaymentStatus;
import com.checkout.payment.gateway.core.model.PaymentBom;
import com.checkout.payment.gateway.apiprovider.mapper.BankGatewayMapper;
import com.checkout.payment.gateway.apiprovider.model.BankRequest;
import com.checkout.payment.gateway.apiprovider.model.BankResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class BankGatewayMapperTest {

  @Autowired
  private BankGatewayMapper bankGatewayMapper;

  @Test
  void toBankRequest_fromPaymentBom_mapsAllFieldsAndFormatsExpiryDate() {
    PaymentBom bom = PaymentBom.builder()
        .cardNumber("2222405343248877")
        .expiryMonth(6)
        .expiryYear(2027)
        .currency("USD")
        .amount(250)
        .cvv("123")
        .build();

    BankRequest bankRequest = bankGatewayMapper.toBankRequest(bom);

    assertThat(bankRequest.getCardNumber()).isEqualTo("2222405343248877");
    assertThat(bankRequest.getExpiryDate()).isEqualTo("06/2027");
    assertThat(bankRequest.getCvv()).isEqualTo("123");
    assertThat(bankRequest.getCurrency()).isEqualTo("USD");
    assertThat(bankRequest.getAmount()).isEqualTo(250);
  }

  @Test
  void toBankRequest_singleDigitMonth_isZeroPadded() {
    PaymentBom bom = PaymentBom.builder()
        .cardNumber("2222405343248877")
        .expiryMonth(1)
        .expiryYear(2027)
        .currency("USD")
        .amount(250)
        .cvv("123")
        .build();

    assertThat(bankGatewayMapper.toBankRequest(bom).getExpiryDate()).isEqualTo("01/2027");
  }

  @Test
  void enrichFromBankResponse_whenAuthorized_setsStatusAndAuthorizationCode() {
    PaymentBom bom = PaymentBom.builder()
        .cardNumber("2222405343248877")
        .expiryMonth(6)
        .expiryYear(2027)
        .currency("USD")
        .amount(250)
        .cvv("123")
        .build();

    assertThat(bom.getStatus()).isNull();
    assertThat(bom.getAuthorizationCode()).isNull();

    BankResponse bankResponse = BankResponse.builder()
        .authorized(true)
        .authorizationCode("f0a9b2c3-d4e5-6789-abcd-ef0123456789")
        .build();

    bankGatewayMapper.enrichFromBankResponse(bom, bankResponse);

    assertThat(bom.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
    assertThat(bom.getAuthorizationCode()).isEqualTo("f0a9b2c3-d4e5-6789-abcd-ef0123456789");
    // All other fields must remain untouched
    assertThat(bom.getCardNumber()).isEqualTo("2222405343248877");
    assertThat(bom.getCvv()).isEqualTo("123");
  }

  @Test
  void enrichFromBankResponse_whenDeclined_setsStatusAndEmptyAuthorizationCode() {
    PaymentBom bom = PaymentBom.builder()
        .cardNumber("2222405343248112")
        .expiryMonth(6)
        .expiryYear(2027)
        .currency("USD")
        .amount(250)
        .cvv("123")
        .build();
    
    assertThat(bom.getStatus()).isNull();
    assertThat(bom.getAuthorizationCode()).isNull();

    BankResponse bankResponse = BankResponse.builder()
        .authorized(false)
        .authorizationCode("")
        .build();

    bankGatewayMapper.enrichFromBankResponse(bom, bankResponse);

    assertThat(bom.getStatus()).isEqualTo(PaymentStatus.DECLINED);
    assertThat(bom.getAuthorizationCode()).isEmpty();
    // All other fields must remain untouched
    assertThat(bom.getCardNumber()).isEqualTo("2222405343248112");
    assertThat(bom.getCvv()).isEqualTo("123");
  }
}
