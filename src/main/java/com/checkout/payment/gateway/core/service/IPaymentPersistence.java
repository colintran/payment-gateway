package com.checkout.payment.gateway.core.service;

import com.checkout.payment.gateway.core.model.PaymentBom;
import java.util.Optional;
import java.util.UUID;

public interface IPaymentPersistence {
  void add(PaymentBom payment);

  Optional<PaymentBom> get(UUID id);
}
