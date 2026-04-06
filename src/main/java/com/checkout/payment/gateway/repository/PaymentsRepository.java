package com.checkout.payment.gateway.repository;

import com.checkout.payment.gateway.repository.model.PaymentEntity;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentsRepository {

  private final ConcurrentHashMap<UUID, PaymentEntity> payments = new ConcurrentHashMap<>();

  public void add(PaymentEntity payment) {
    payments.put(payment.getId(), payment);
  }

  public Optional<PaymentEntity> get(UUID id) {
    return Optional.ofNullable(payments.get(id));
  }

}
