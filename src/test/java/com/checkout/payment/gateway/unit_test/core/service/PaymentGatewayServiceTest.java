package com.checkout.payment.gateway.unit_test.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;

import com.checkout.payment.gateway.core.service.IBankGateway;
import com.checkout.payment.gateway.apiprovider.exception.BankAdapterException;
import com.checkout.payment.gateway.core.exception.PaymentNotFoundException;
import com.checkout.payment.gateway.core.model.PaymentBom;
import com.checkout.payment.gateway.core.service.PaymentGatewayService;
import com.checkout.payment.gateway.core.service.IPaymentPersistence;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentGatewayServiceTest {

  @Mock
  IPaymentPersistence paymentsRepository;
  @Mock
  IBankGateway bankService;

  @InjectMocks PaymentGatewayService paymentGatewayService;

  // ── getPaymentById ────────────────────────────────────────────────────────────

  @Test
  void getPaymentById_found_returnsMappedBom() {
    UUID id = UUID.randomUUID();
    PaymentBom expectedBom = PaymentBom.builder().id(id).currency("USD").amount(100).build();
    given(paymentsRepository.get(id)).willReturn(Optional.of(expectedBom));

    PaymentBom result = paymentGatewayService.getPaymentById(id);

    assertThat(result).isEqualTo(expectedBom);
    then(paymentsRepository).should(times(1)).get(id);
  }

  @Test
  void getPaymentById_notFound_throwsPaymentNotFoundException() {
    UUID id = UUID.randomUUID();
    given(paymentsRepository.get(id)).willReturn(Optional.empty());

    assertThatThrownBy(() -> paymentGatewayService.getPaymentById(id))
        .isInstanceOf(PaymentNotFoundException.class)
        .hasMessageContaining("Payment ID not found");

    then(paymentsRepository).should(times(1)).get(id);
  }

  // ── processPayment ────────────────────────────────────────────────────────────

  @Test
  void processPayment_bankAuthorizes_returnsEnrichedBomAndPersists() {
    PaymentBom bom = PaymentBom.builder()
        .cardNumber("2222405343248877").currency("USD").amount(100).build();
    given(bankService.processPayment(bom)).willReturn(bom);

    PaymentBom result = paymentGatewayService.processPayment(bom);

    assertThat(result).isSameAs(bom);
    assertThat(result.getId()).isNotNull();
    then(bankService).should(times(1)).processPayment(bom);
    then(paymentsRepository).should(times(1)).add(bom);
  }

  @Test
  void processPayment_bankThrowsException_propagatesBankAdapterException() {
    PaymentBom bom = PaymentBom.builder()
        .cardNumber("2222405343248877").currency("USD").amount(100).build();
    given(bankService.processPayment(bom))
        .willThrow(new BankAdapterException("Bank unreachable"));

    assertThatThrownBy(() -> paymentGatewayService.processPayment(bom))
        .isInstanceOf(BankAdapterException.class)
        .hasMessageContaining("Bank unreachable");

    then(bankService).should(times(1)).processPayment(bom);
    then(paymentsRepository).shouldHaveNoInteractions();
  }
}
