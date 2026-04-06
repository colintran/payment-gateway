package com.checkout.payment.gateway.core.service;

import com.checkout.payment.gateway.core.model.PaymentBom;

public interface IBankGateway {
  PaymentBom processPayment(PaymentBom bom);
}
