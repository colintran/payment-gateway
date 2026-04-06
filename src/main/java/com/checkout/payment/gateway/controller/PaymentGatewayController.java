package com.checkout.payment.gateway.controller;

import com.checkout.payment.gateway.controller.mapper.PaymentGatewayControllerMapper;
import com.checkout.payment.gateway.controller.model.PaymentResponse;
import com.checkout.payment.gateway.controller.model.PostPaymentRequest;
import com.checkout.payment.gateway.controller.validator.PostPaymentRequestValidator;
import com.checkout.payment.gateway.core.exception.GenericException;
import com.checkout.payment.gateway.core.service.IPaymentGatewayService;
import java.util.UUID;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class PaymentGatewayController {
  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayController.class);

  private final IPaymentGatewayService paymentGatewayService;
  private final PaymentGatewayControllerMapper controllerMapper;
  private final PostPaymentRequestValidator postPaymentRequestValidator;

  public PaymentGatewayController(IPaymentGatewayService paymentGatewayService,
      PaymentGatewayControllerMapper controllerMapper,
      PostPaymentRequestValidator postPaymentRequestValidator) {
    this.paymentGatewayService = paymentGatewayService;
    this.controllerMapper = controllerMapper;
    this.postPaymentRequestValidator = postPaymentRequestValidator;
  }

  @GetMapping("/v1/payment/{paymentId}")
  public ResponseEntity<PaymentResponse> getPaymentDetailsById(@PathVariable UUID paymentId) {
    try {
      LOG.info("Requesting access to payment with ID {}", paymentId);
      return new ResponseEntity<>(controllerMapper.toPaymentResponse(paymentGatewayService.getPaymentById(paymentId)), HttpStatus.OK);
    } catch (GenericException e) {
      throw e;
    } catch (Exception e) {
      // Transform any unexpected exceptions into a generic exception to avoid leaking internal details
      throw new GenericException("Unexpected error while retrieving payment", e);
    }
  }

  @PostMapping("/v1/payment")
  public ResponseEntity<PaymentResponse> processPayment(@Valid @RequestBody PostPaymentRequest paymentRequest) {
    try {
      LOG.info("Requesting to process payment: {}", paymentRequest);
      postPaymentRequestValidator.validate(paymentRequest);
      return new ResponseEntity<>(controllerMapper.toPaymentResponse(paymentGatewayService.processPayment(controllerMapper.toPaymentBom(paymentRequest))), HttpStatus.CREATED);
    } catch (GenericException e) {
      throw e;
    } catch (Exception e) {
      // Transform any unexpected exceptions into a generic exception to avoid leaking internal details
      throw new GenericException("Unexpected error while processing payment", e);
    }
  }
}
