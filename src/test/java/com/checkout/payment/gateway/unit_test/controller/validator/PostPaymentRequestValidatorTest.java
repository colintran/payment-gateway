package com.checkout.payment.gateway.unit_test.controller.validator;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.checkout.payment.gateway.controller.exception.InvalidRequestException;
import com.checkout.payment.gateway.controller.model.PostPaymentRequest;
import com.checkout.payment.gateway.controller.validator.PostPaymentRequestValidator;
import java.time.YearMonth;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PostPaymentRequestValidatorTest {

  private PostPaymentRequestValidator validator;

  @BeforeEach
  void setUp() {
    validator = new PostPaymentRequestValidator();
  }

  // --- Currency validation ---

  @Test
  void whenCurrencyIsValidThenNoExceptionThrown() {
    PostPaymentRequest request = validRequest();
    request.setCurrency("USD");

    assertThatNoException().isThrownBy(() -> validator.validate(request));
  }

  @Test
  void whenCurrencyIsLowerCaseValidThenNoExceptionThrown() {
    PostPaymentRequest request = validRequest();
    request.setCurrency("gbp");

    assertThatNoException().isThrownBy(() -> validator.validate(request));
  }

  @Test
  void whenCurrencyIsInvalidThenInvalidRequestExceptionThrown() {
    PostPaymentRequest request = validRequest();
    request.setCurrency("XYZ");

    assertThatThrownBy(() -> validator.validate(request))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessageContaining("Invalid currency: XYZ");
  }

  @Test
  void whenCurrencyIsEmptyStringThenInvalidRequestExceptionThrown() {
    PostPaymentRequest request = validRequest();
    request.setCurrency("");

    assertThatThrownBy(() -> validator.validate(request))
        .isInstanceOf(InvalidRequestException.class);
  }

  // --- Expiry date validation ---

  @Test
  void whenExpiryIsInFutureThenNoExceptionThrown() {
    PostPaymentRequest request = validRequest();
    YearMonth future = YearMonth.now().plusMonths(1);
    request.setExpiryMonth(future.getMonthValue());
    request.setExpiryYear(future.getYear());

    assertThatNoException().isThrownBy(() -> validator.validate(request));
  }

  @Test
  void whenExpiryIsCurrentMonthThenInvalidRequestExceptionThrown() {
    PostPaymentRequest request = validRequest();
    YearMonth now = YearMonth.now();
    request.setExpiryMonth(now.getMonthValue());
    request.setExpiryYear(now.getYear());

    assertThatThrownBy(() -> validator.validate(request))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessageContaining("must be in the future");
  }

  @Test
  void whenExpiryIsInPastThenInvalidRequestExceptionThrown() {
    PostPaymentRequest request = validRequest();
    YearMonth past = YearMonth.now().minusMonths(1);
    request.setExpiryMonth(past.getMonthValue());
    request.setExpiryYear(past.getYear());

    assertThatThrownBy(() -> validator.validate(request))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessageContaining("must be in the future");
  }

  @Test
  void whenExpiryYearIsInPastThenInvalidRequestExceptionThrown() {
    PostPaymentRequest request = validRequest();
    YearMonth yearMonthNow = YearMonth.now();
    request.setExpiryMonth(yearMonthNow.getMonthValue());
    request.setExpiryYear(yearMonthNow.getYear()-1);

    assertThatThrownBy(() -> validator.validate(request))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessageContaining("must be in the future");
  }

  // --- Helper ---

  private PostPaymentRequest validRequest() {
    PostPaymentRequest request = new PostPaymentRequest();
    YearMonth future = YearMonth.now().plusYears(1);
    request.setCardNumber("1234567890123456");
    request.setCvv("123");
    request.setCurrency("USD");
    request.setAmount(100);
    request.setExpiryMonth(future.getMonthValue());
    request.setExpiryYear(future.getYear());
    return request;
  }
}

