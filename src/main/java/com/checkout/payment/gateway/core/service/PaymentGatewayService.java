package com.checkout.payment.gateway.core.service;

import com.checkout.payment.gateway.core.exception.PaymentNotFoundException;
import com.checkout.payment.gateway.core.model.PaymentBom;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService implements IPaymentGatewayService {
  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayService.class);

  private final IPaymentPersistence paymentPersistence;
  private final IBankGateway bankService;

  public PaymentGatewayService(IPaymentPersistence paymentPersistence,
      IBankGateway bankService) {
    this.paymentPersistence = paymentPersistence;
    this.bankService = bankService;
  }

  @Override
  public PaymentBom getPaymentById(UUID id) {
    return paymentPersistence.get(id)
        .orElseThrow(() -> new PaymentNotFoundException("Payment ID not found"));
  }

  @Override
  public PaymentBom processPayment(PaymentBom bom) {
    LOG.info("Processing payment");
    PaymentBom enrichedBom = bankService.processPayment(bom);
    enrichedBom.setId(UUID.randomUUID());
    LOG.info("Saving payment details");
    paymentPersistence.add(enrichedBom);
    return enrichedBom;
  }
}
