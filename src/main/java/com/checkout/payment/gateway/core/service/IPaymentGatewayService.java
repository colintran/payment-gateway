package com.checkout.payment.gateway.core.service;

import com.checkout.payment.gateway.core.model.PaymentBom;
import java.util.UUID;

public interface IPaymentGatewayService {
  PaymentBom getPaymentById(UUID id);
  PaymentBom processPayment(PaymentBom bom);
}
