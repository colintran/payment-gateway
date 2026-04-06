package com.checkout.payment.gateway.unit_test.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.controller.PaymentGatewayController;
import com.checkout.payment.gateway.controller.model.PaymentResponse;
import com.checkout.payment.gateway.core.enums.PaymentStatus;
import com.checkout.payment.gateway.apiprovider.exception.BankAdapterException;
import com.checkout.payment.gateway.controller.exception.handler.CommonExceptionHandler;
import com.checkout.payment.gateway.core.exception.GenericException;
import com.checkout.payment.gateway.core.exception.InvalidCardNumberException;
import com.checkout.payment.gateway.controller.exception.InvalidRequestException;
import com.checkout.payment.gateway.controller.mapper.PaymentGatewayControllerMapper;
import com.checkout.payment.gateway.core.model.PaymentBom;
import com.checkout.payment.gateway.controller.model.PostPaymentRequest;
import com.checkout.payment.gateway.core.service.IPaymentGatewayService;
import com.checkout.payment.gateway.controller.validator.PostPaymentRequestValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@WebMvcTest(PaymentGatewayController.class)
@Import(CommonExceptionHandler.class)
class PaymentGatewayControllerTest {

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper objectMapper;
  @MockBean
  IPaymentGatewayService paymentGatewayService;
  @MockBean PaymentGatewayControllerMapper controllerMapper;
  @MockBean PostPaymentRequestValidator postPaymentRequestValidator;

  // ─── GET /api/v1/payment/{id} ────────────────────────────────────────────────────

  @Test
  void getPayment_ok_returns200WithPayment() throws Exception {
    UUID id = UUID.randomUUID();
    PaymentBom bom = PaymentBom.builder().id(id).build();
    PaymentResponse response = new PaymentResponse();
    response.setId(id);
    response.setStatus(PaymentStatus.AUTHORIZED);
    response.setAmount(100);
    response.setCurrency("USD");
    given(paymentGatewayService.getPaymentById(any())).willReturn(bom);
    given(controllerMapper.toPaymentResponse(bom)).willReturn(response);

    mvc.perform(MockMvcRequestBuilders.get("/api/v1/payment/" + id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(PaymentStatus.AUTHORIZED.getName()))
        .andExpect(jsonPath("$.amount").value(100));

    then(paymentGatewayService).should(times(1)).getPaymentById(id);
    then(controllerMapper).should(times(1)).toPaymentResponse(bom);
  }

  @Test
  void getPayment_invalidUuidPathVariable_returns400WithFriendlyMessage() throws Exception {
    mvc.perform(MockMvcRequestBuilders.get("/api/v1/payment/not-a-uuid"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Rejected - Bad request: Invalid value 'not-a-uuid' for parameter 'paymentId'"));

    then(paymentGatewayService).shouldHaveNoInteractions();
    then(controllerMapper).shouldHaveNoInteractions();
  }

  @Test
  void getPayment_serviceThrowsGenericException_propagatesAs500() throws Exception {
    given(paymentGatewayService.getPaymentById(any()))
        .willThrow(new GenericException("Unexpected error while retrieving payment"));

    mvc.perform(MockMvcRequestBuilders.get("/api/v1/payment/" + UUID.randomUUID()))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.message").value("Internal Server Error"));

    then(paymentGatewayService).should(times(1)).getPaymentById(any());
    then(controllerMapper).shouldHaveNoInteractions();
  }

  @Test
  void getPayment_serviceThrowsRuntimeException_wrappedIntoGenericAnd500() throws Exception {
    given(paymentGatewayService.getPaymentById(any()))
        .willThrow(new RuntimeException("unexpected"));

    mvc.perform(MockMvcRequestBuilders.get("/api/v1/payment/" + UUID.randomUUID()))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.message").value("Internal Server Error"));

    then(paymentGatewayService).should(times(1)).getPaymentById(any());
    then(controllerMapper).shouldHaveNoInteractions();
  }

  // ─── POST /api/v1/payment ────────────────────────────────────────────────────────

  @Test
  void processPayment_ok_returns201WithResponse() throws Exception {
    PostPaymentRequest request = validPostPaymentRequest();
    PaymentBom bom = PaymentBom.builder()
        .id(UUID.randomUUID())
        .cardNumber("2222405343248877")
        .currency("USD")
        .amount(100)
        .build();
    PaymentResponse response = new PaymentResponse();
    response.setId(bom.getId());
    response.setStatus(PaymentStatus.AUTHORIZED);
    response.setAmount(100);
    response.setCurrency("USD");

    given(controllerMapper.toPaymentBom(any())).willReturn(bom);
    given(paymentGatewayService.processPayment(bom)).willReturn(bom);
    given(controllerMapper.toPaymentResponse(bom)).willReturn(response);

    mvc.perform(MockMvcRequestBuilders.post("/api/v1/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value(PaymentStatus.AUTHORIZED.getName()))
        .andExpect(jsonPath("$.amount").value(100));

    then(postPaymentRequestValidator).should(times(1)).validate(request);
    then(controllerMapper).should(times(1)).toPaymentBom(request);
    then(paymentGatewayService).should(times(1)).processPayment(bom);
    then(controllerMapper).should(times(1)).toPaymentResponse(bom);
  }

  @Test
  void processPayment_serviceThrowsGenericException_propagatesAs500() throws Exception {
    PaymentBom bom = PaymentBom.builder().build();
    given(controllerMapper.toPaymentBom(any())).willReturn(bom);
    given(paymentGatewayService.processPayment(bom))
        .willThrow(new GenericException("Unexpected error while processing payment"));

    mvc.perform(MockMvcRequestBuilders.post("/api/v1/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(validPostPaymentRequest())))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.message").value("Internal Server Error"));

    then(paymentGatewayService).should(times(1)).processPayment(bom);
    then(controllerMapper).should(times(0)).toPaymentResponse(any());
  }

  @Test
  void processPayment_serviceThrowsRuntimeException_wrappedIntoGenericAnd500() throws Exception {
    PaymentBom bom = PaymentBom.builder().build();
    given(controllerMapper.toPaymentBom(any())).willReturn(bom);
    given(paymentGatewayService.processPayment(bom))
        .willThrow(new RuntimeException("unexpected"));

    mvc.perform(MockMvcRequestBuilders.post("/api/v1/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(validPostPaymentRequest())))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.message").value("Internal Server Error"));

    then(paymentGatewayService).should(times(1)).processPayment(bom);
    then(controllerMapper).should(times(0)).toPaymentResponse(any());
  }

  @Test
  void getPayment_mapperThrowsInvalidCardNumberException_returns500() throws Exception {
    UUID id = UUID.randomUUID();
    PaymentBom bom = PaymentBom.builder().id(id).build();
    given(paymentGatewayService.getPaymentById(any())).willReturn(bom);
    given(controllerMapper.toPaymentResponse(bom))
        .willThrow(new InvalidCardNumberException("Invalid card number: cannot extract last four digits from value of length null"));

    mvc.perform(MockMvcRequestBuilders.get("/api/v1/payment/" + id))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.message").value("Internal Server Error"));

    then(paymentGatewayService).should(times(1)).getPaymentById(id);
    then(controllerMapper).should(times(1)).toPaymentResponse(bom);
  }

  // ─── CommonExceptionHandler coverage ────────────────────────────────────

  @Test
  void processPayment_serviceThrowsInvalidRequestException_returns400() throws Exception {
    PaymentBom bom = PaymentBom.builder().build();
    given(controllerMapper.toPaymentBom(any())).willReturn(bom);
    given(paymentGatewayService.processPayment(bom))
        .willThrow(new InvalidRequestException("Expired card"));

    mvc.perform(MockMvcRequestBuilders.post("/api/v1/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(validPostPaymentRequest())))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Rejected - Bad request: Expired card"));

    then(paymentGatewayService).should(times(1)).processPayment(bom);
    then(controllerMapper).should(times(0)).toPaymentResponse(any());
  }

  @Test
  void processPayment_serviceThrowsBankAdapterException_returns502() throws Exception {
    PaymentBom bom = PaymentBom.builder().build();
    given(controllerMapper.toPaymentBom(any())).willReturn(bom);
    given(paymentGatewayService.processPayment(bom))
        .willThrow(new BankAdapterException("Bank unreachable"));

    mvc.perform(MockMvcRequestBuilders.post("/api/v1/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(validPostPaymentRequest())))
        .andExpect(status().isBadGateway())
        .andExpect(jsonPath("$.message").value("Payment processing unavailable"));

    then(paymentGatewayService).should(times(1)).processPayment(bom);
    then(controllerMapper).should(times(0)).toPaymentResponse(any());
  }

  @Test
  void processPayment_malformedJson_returns400() throws Exception {
    mvc.perform(MockMvcRequestBuilders.post("/api/v1/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{ invalid json }"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("Rejected - Bad request:")));
  }

  private PostPaymentRequest validPostPaymentRequest() {
    return PostPaymentRequest.builder()
        .cardNumber("2222405343248877")
        .expiryMonth(LocalDate.now().getMonthValue())
        .expiryYear(LocalDate.now().getYear() + 1)
        .currency("USD")
        .amount(100)
        .cvv("123")
        .build();
  }
}
