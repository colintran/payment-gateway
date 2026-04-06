package com.checkout.payment.gateway.repository;

import com.checkout.payment.gateway.core.model.PaymentBom;
import com.checkout.payment.gateway.core.service.IPaymentPersistence;
import com.checkout.payment.gateway.repository.mapper.PaymentEntityMapper;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class PaymentPersistence implements IPaymentPersistence {

  private final PaymentsRepository paymentsRepository;
  private final PaymentEntityMapper paymentEntityMapper;

  public PaymentPersistence(PaymentsRepository paymentsRepository,
      PaymentEntityMapper paymentEntityMapper) {
    this.paymentsRepository = paymentsRepository;
    this.paymentEntityMapper = paymentEntityMapper;
  }

  @Override
  public void add(PaymentBom payment) {
    paymentsRepository.add(paymentEntityMapper.toPaymentEntity(payment));
  }

  @Override
  public Optional<PaymentBom> get(UUID id) {
    return paymentsRepository.get(id).map(paymentEntityMapper::toPaymentBom);
  }
}
