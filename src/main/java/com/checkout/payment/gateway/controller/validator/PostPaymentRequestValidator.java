package com.checkout.payment.gateway.controller.validator;

import com.checkout.payment.gateway.controller.exception.InvalidRequestException;
import com.checkout.payment.gateway.controller.model.PostPaymentRequest;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Currency;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class PostPaymentRequestValidator {
  private static final Logger LOG = LoggerFactory.getLogger(PostPaymentRequestValidator.class);

  private static final Set<String> VALID_CURRENCY_CODES =
      Arrays.stream(Currency.getAvailableCurrencies().toArray(new Currency[0]))
          .map(Currency::getCurrencyCode)
          .collect(Collectors.toSet());

  public void validate(PostPaymentRequest request) {
    LOG.info("Validating request");
    validateCurrency(request.getCurrency());
    validateExpiryDate(request.getExpiryMonth(), request.getExpiryYear());
  }

  private void validateCurrency(String currency) {
    if (!VALID_CURRENCY_CODES.contains(currency.toUpperCase())) {
      throw new InvalidRequestException("Invalid currency: " + currency);
    }
  }

  private void validateExpiryDate(Integer month, Integer year) {
    YearMonth expiry = YearMonth.of(year, month);
    if (!expiry.isAfter(YearMonth.now())) { // strictly in the future, same month is not valid
      throw new InvalidRequestException(
          "Card expiry " + month + "/" + year + " must be in the future");
    }
  }
}

