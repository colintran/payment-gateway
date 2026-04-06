package com.checkout.payment.gateway.unit_test.apiprovider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.checkout.payment.gateway.apiprovider.BankService;
import com.checkout.payment.gateway.apiprovider.exception.BankAdapterException;
import com.checkout.payment.gateway.apiprovider.mapper.BankGatewayMapper;
import com.checkout.payment.gateway.apiprovider.model.BankRequest;
import com.checkout.payment.gateway.apiprovider.model.BankResponse;
import com.checkout.payment.gateway.core.model.PaymentBom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestBodySpec;
import org.springframework.web.client.RestClient.RequestBodyUriSpec;
import org.springframework.web.client.RestClient.ResponseSpec;

class BankServiceTest {

  private RestClient restClient;
  private ResponseSpec responseSpec;
  private BankGatewayMapper bankGatewayMapper;
  private BankService bankService;

  @BeforeEach
  void setUp() {
    restClient = mock(RestClient.class, Mockito.RETURNS_DEEP_STUBS);
    responseSpec = mock(ResponseSpec.class);
    bankGatewayMapper = mock(BankGatewayMapper.class);

    RequestBodyUriSpec requestBodyUriSpec = mock(RequestBodyUriSpec.class);
    RequestBodySpec requestBodySpec = mock(RequestBodySpec.class);

    when(restClient.post()).thenReturn(requestBodyUriSpec);
    when(requestBodyUriSpec.uri(anyString())).thenReturn(requestBodySpec);
    when(requestBodySpec.body(any(Object.class))).thenReturn(requestBodySpec);
    when(requestBodySpec.retrieve()).thenReturn(responseSpec);
    when(bankGatewayMapper.toBankRequest(any())).thenReturn(new BankRequest());

    bankService = new BankService(restClient, bankGatewayMapper);
  }

  // --- Happy path ---

  @Test
  void whenBankReturnsAuthorizedThenBomIsEnrichedAndReturned() {
    PaymentBom bom = PaymentBom.builder().cardNumber("2222405343248877").currency("USD").amount(100).build();
    BankResponse bankResponse = authorizedResponse("auth-123");
    when(responseSpec.body(BankResponse.class)).thenReturn(bankResponse);

    PaymentBom result = bankService.processPayment(bom);

    assertThat(result).isSameAs(bom);
    verify(bankGatewayMapper).enrichFromBankResponse(bom, bankResponse);
  }

  @Test
  void whenBankReturnsDeclinedThenBomIsEnrichedAndReturned() {
    PaymentBom bom = PaymentBom.builder().cardNumber("2222405343248112").currency("USD").amount(100).build();
    BankResponse bankResponse = declinedResponse();
    when(responseSpec.body(BankResponse.class)).thenReturn(bankResponse);

    PaymentBom result = bankService.processPayment(bom);

    assertThat(result).isSameAs(bom);
    verify(bankGatewayMapper).enrichFromBankResponse(bom, bankResponse);
  }

  // --- Null response ---

  @Test
  void whenBankReturnsNullBodyThenBankAdapterExceptionThrown() {
    PaymentBom bom = PaymentBom.builder().build();
    when(responseSpec.body(BankResponse.class)).thenReturn(null);

    assertThatThrownBy(() -> bankService.processPayment(bom))
        .isInstanceOf(BankAdapterException.class)
        .hasMessageContaining("Bank returned empty response");
  }

  // --- HTTP errors ---

  @Test
  void whenBankReturns4xxThenBankAdapterExceptionThrown() {
    PaymentBom bom = PaymentBom.builder().build();
    when(responseSpec.body(BankResponse.class))
        .thenThrow(HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "Bad Request", null, null, null));

    assertThatThrownBy(() -> bankService.processPayment(bom))
        .isInstanceOf(BankAdapterException.class)
        .hasMessageContaining("Error calling bank");
  }

  @Test
  void whenBankReturns5xxThenBankAdapterExceptionThrown() {
    PaymentBom bom = PaymentBom.builder().build();
    when(responseSpec.body(BankResponse.class))
        .thenThrow(HttpServerErrorException.create(HttpStatus.INTERNAL_SERVER_ERROR, "Server Error", null, null, null));

    assertThatThrownBy(() -> bankService.processPayment(bom))
        .isInstanceOf(BankAdapterException.class)
        .hasMessageContaining("Error calling bank");
  }

  // --- Connectivity errors ---

  @Test
  void whenBankIsUnreachableThenBankAdapterExceptionThrown() {
    PaymentBom bom = PaymentBom.builder().build();
    when(responseSpec.body(BankResponse.class))
        .thenThrow(new ResourceAccessException("Connection refused"));

    assertThatThrownBy(() -> bankService.processPayment(bom))
        .isInstanceOf(BankAdapterException.class)
        .hasMessageContaining("Error calling bank");
  }

  @Test
  void whenBankThrowsExceptionThenBankAdapterExceptionThrown() {
    PaymentBom bom = PaymentBom.builder().build();
    when(responseSpec.body(BankResponse.class))
        .thenThrow(new RuntimeException("Exception happened"));

    assertThatThrownBy(() -> bankService.processPayment(bom))
        .isInstanceOf(BankAdapterException.class)
        .hasMessageContaining("Error calling bank");
  }

  // --- Helpers ---

  private BankResponse authorizedResponse(String authCode) {
    return BankResponse.builder()
        .authorized(true)
        .authorizationCode(authCode)
        .build();
  }

  private BankResponse declinedResponse() {
    return BankResponse.builder()
        .authorized(false)
        .build();
  }
}

