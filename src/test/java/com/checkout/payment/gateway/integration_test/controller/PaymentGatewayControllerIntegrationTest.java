package com.checkout.payment.gateway.integration_test.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.core.enums.PaymentStatus;
import com.checkout.payment.gateway.controller.model.PostPaymentRequest;
import com.checkout.payment.gateway.core.service.IBankGateway;
import com.checkout.payment.gateway.core.model.PaymentBom;
import com.checkout.payment.gateway.repository.PaymentPersistence;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentGatewayControllerIntegrationTest {

  @Autowired
  private MockMvc mvc;
  @Autowired
  private ObjectMapper objectMapper;
  @SpyBean
  PaymentPersistence paymentsRepository;
  @MockBean
  IBankGateway bankApi;

  @AfterEach
  void tearDown() {
    // Clear the in-memory repository after each test to ensure test isolation
    // Using reflection to access the private 'payments' field inside PaymentsRepository
    Object innerRepo = ReflectionTestUtils.getField(paymentsRepository, "paymentsRepository");
    Map<?, ?> payments = (Map<?, ?>) ReflectionTestUtils.getField(innerRepo, "payments");
    assertThat(payments).as("repository 'payments' field must exist").isNotNull();
    payments.clear();
  }

  @Test
  void whenPaymentWithIdExistThenCorrectPaymentIsReturned() throws Exception {
    PaymentBom payment = PaymentBom.builder()
        .id(UUID.randomUUID())
        .amount(10)
        .currency("USD")
        .status(PaymentStatus.AUTHORIZED)
        .expiryMonth(12)
        .expiryYear(2024)
        .cardNumber("2222405343248877")
        .authorizationCode("0bb07405-6d44-4b50-a14f-7ae0beff13ad")
        .build();

    paymentsRepository.add(payment);

    mvc.perform(MockMvcRequestBuilders.get("/api/v1/payment/" + payment.getId()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(payment.getStatus().getName()))
        .andExpect(jsonPath("$.cardNumberLastFour").value("8877"))
        .andExpect(jsonPath("$.expiryMonth").value(payment.getExpiryMonth()))
        .andExpect(jsonPath("$.expiryYear").value(payment.getExpiryYear()))
        .andExpect(jsonPath("$.currency").value(payment.getCurrency()))
        .andExpect(jsonPath("$.amount").value(payment.getAmount()));
  }

  @Test
  void whenPaymentWithIdDoesNotExistThen404IsReturned() throws Exception {
    mvc.perform(MockMvcRequestBuilders.get("/api/v1/payment/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Payment ID not found"));
  }

  @Test
  void whenValidPaymentRequestThenAuthorizedResponseIsReturned() throws Exception {
    int expiryYear = LocalDate.now().getYear() + 1;
    int expiryMonth = LocalDate.now().getMonthValue();

    PostPaymentRequest request = PostPaymentRequest.builder()
        .cardNumber("2222405343248877")
        .expiryMonth(expiryMonth)
        .expiryYear(expiryYear)
        .currency("USD")
        .amount(100)
        .cvv("123")
        .build();

    given(bankApi.processPayment(any())).willAnswer(invocation -> {
      PaymentBom bom = invocation.getArgument(0);
      bom.setStatus(PaymentStatus.AUTHORIZED);
      bom.setAuthorizationCode("f0a9b2c3-d4e5-6789-abcd-ef0123456789");
      return bom;
    });

    String responseBody = mvc.perform(MockMvcRequestBuilders.post("/api/v1/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value(PaymentStatus.AUTHORIZED.getName()))
        .andExpect(jsonPath("$.cardNumberLastFour").value("8877"))
        .andExpect(jsonPath("$.currency").value("USD"))
        .andExpect(jsonPath("$.amount").value(100))
        .andReturn().getResponse().getContentAsString();

    UUID savedId = UUID.fromString(objectMapper.readTree(responseBody).get("id").asText());

    // Verify the payment was persisted — check repository for full details
    PaymentBom stored = paymentsRepository.get(savedId).orElseThrow();
    assertThat(stored.getId()).isEqualTo(savedId);
    assertThat(stored.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
    // Repository stores only the last four digits; bom.cardNumber reflects that on retrieval
    assertThat(stored.getCardNumber()).isEqualTo("8877");
    assertThat(stored.getCurrency()).isEqualTo("USD");
    assertThat(stored.getAmount()).isEqualTo(100);
    assertThat(stored.getAuthorizationCode()).isEqualTo("f0a9b2c3-d4e5-6789-abcd-ef0123456789");
  }

  @Test
  void whenBankDeclinesPaymentThenDeclinedResponseIsReturned() throws Exception {
    int expiryYear = LocalDate.now().getYear() + 1;
    int expiryMonth = LocalDate.now().getMonthValue();

    PostPaymentRequest request = PostPaymentRequest.builder()
        .cardNumber("2222405343248112")
        .expiryMonth(expiryMonth)
        .expiryYear(expiryYear)
        .currency("USD")
        .amount(100)
        .cvv("123")
        .build();

    given(bankApi.processPayment(any())).willAnswer(invocation -> {
      PaymentBom bom = invocation.getArgument(0);
      bom.setStatus(PaymentStatus.DECLINED);
      bom.setAuthorizationCode("");
      return bom;
    });

    String responseBody = mvc.perform(MockMvcRequestBuilders.post("/api/v1/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value(PaymentStatus.DECLINED.getName()))
        .andExpect(jsonPath("$.cardNumberLastFour").value("8112"))
        .andExpect(jsonPath("$.currency").value("USD"))
        .andExpect(jsonPath("$.amount").value(100))
        .andReturn().getResponse().getContentAsString();

    UUID savedId = UUID.fromString(objectMapper.readTree(responseBody).get("id").asText());

    // Verify declined payment is still persisted with DECLINED status and empty auth code
    PaymentBom stored = paymentsRepository.get(savedId).orElseThrow();
    assertThat(stored.getStatus()).isEqualTo(PaymentStatus.DECLINED);
    assertThat(stored.getAuthorizationCode()).isEmpty();
  }

  @Test
  void whenCardNumberIsTooShortThenBadRequestIsReturned() throws Exception {
    int expiryYear = LocalDate.now().getYear() + 1;
    int expiryMonth = LocalDate.now().getMonthValue();

    PostPaymentRequest request = PostPaymentRequest.builder()
        .cardNumber("123456")   // too short — must be 14-19 digits
        .expiryMonth(expiryMonth)
        .expiryYear(expiryYear)
        .currency("USD")
        .amount(100)
        .cvv("123")
        .build();

    mvc.perform(MockMvcRequestBuilders.post("/api/v1/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value(containsString("Card number must be 14-19 numeric characters")));

    verify(bankApi, never()).processPayment(any());
    verify(paymentsRepository, never()).add(any());
  }
}
