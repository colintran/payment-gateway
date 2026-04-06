package com.checkout.payment.gateway.apiprovider;

import com.checkout.payment.gateway.apiprovider.exception.BankAdapterException;
import com.checkout.payment.gateway.core.service.IBankGateway;
import com.checkout.payment.gateway.apiprovider.mapper.BankGatewayMapper;
import com.checkout.payment.gateway.apiprovider.model.BankRequest;
import com.checkout.payment.gateway.apiprovider.model.BankResponse;
import com.checkout.payment.gateway.core.model.PaymentBom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class BankService implements IBankGateway {
  private static final Logger LOG = LoggerFactory.getLogger(BankService.class);
  private final RestClient restClient;
  private final BankGatewayMapper bankGatewayMapper;

  public BankService(RestClient restClient, BankGatewayMapper bankGatewayMapper) {
    this.restClient = restClient;
    this.bankGatewayMapper = bankGatewayMapper;
  }

  @Override
  public PaymentBom processPayment(PaymentBom bom) {
    try {
      LOG.info("Calling bank to process payment");
      BankRequest request = bankGatewayMapper.toBankRequest(bom);
      BankResponse response = restClient.post()
          .uri("/payments")
          .body(request)
          .retrieve()
          .body(BankResponse.class);

      if (response == null) {
        throw new BankAdapterException("Bank returned empty response");
      }
      bankGatewayMapper.enrichFromBankResponse(bom, response);
      return bom;

    } catch (BankAdapterException e) {
      throw e;
    } catch (Exception e) {
      throw new BankAdapterException(
          "Error calling bank: " + e.getMessage(), e);
    }
  }
}
