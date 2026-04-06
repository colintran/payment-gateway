package com.checkout.payment.gateway.unit_test.core.utils;

import com.checkout.payment.gateway.core.exception.InvalidCardNumberException;
import com.checkout.payment.gateway.core.utils.MaskingUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MaskingUtilsTest {

  // ── maskCardNumber ───────────────────────────────────────────────────────────────────

  @Test
  void maskCardNumber_nullInput_returnsFourStars() {
    assertThat(MaskingUtils.maskCardNumber(null)).isEqualTo("****");
  }

  @Test
  void maskCardNumber_shortInput_returnsFourStars() {
    // length < 4 → fallback to 4 stars
    assertThat(MaskingUtils.maskCardNumber("123")).isEqualTo("****");
  }

  @Test
  void maskCardNumber_exactlyFourDigits_returnsOnlyLastFour() {
    assertThat(MaskingUtils.maskCardNumber("1234")).isEqualTo("1234");
  }

  @Test
  void maskCardNumber_normalCard_preservesLengthAndOnlyLast4InClear() {
    String card = "1234567890123456";
    String result = MaskingUtils.maskCardNumber(card);
    assertThat(result).isEqualTo("************3456");
    assertThat(result).hasSize(card.length());
  }

  // ── maskCvv ─────────────────────────────────────────────────────────────────
  @Test
  void maskCvv_threeDigitCvv_returnsThreeStars() {
    assertThat(MaskingUtils.maskCvv("123")).isEqualTo("***");
  }

  @Test
  void maskCvv_fourDigitCvv_returnsFourStars() {
    assertThat(MaskingUtils.maskCvv("1234")).isEqualTo("****");
  }

  @Test
  void maskCvv_emptyCvv_returnsEmptyString() {
    assertThat(MaskingUtils.maskCvv("")).isEqualTo("");
  }

  @Test
  void maskCvv_nullInput_returnsEmptyString() {
    assertThat(MaskingUtils.maskCvv(null)).isEqualTo("");
  }

  @Test
  void maskCvv_notNull_preservesOriginalLength() {
    String cvv = "999999"; // never happens, but should still mask correctly
    assertThat(MaskingUtils.maskCvv(cvv)).hasSize(cvv.length());
  }

  // ── extractLastFour ───────────────────────────────────────────────────────────────────

  @Test
  void extractLastFour_normalCard_returnsLastFourDigits() {
    assertThat(MaskingUtils.extractLastFour("2222405343248877")).isEqualTo("8877");
  }

  @Test
  void extractLastFour_exactlyFourChars_returnsItself() {
    assertThat(MaskingUtils.extractLastFour("8877")).isEqualTo("8877");
  }

  @Test
  void extractLastFour_nullInput_throwsInvalidCardNumberException() {
    assertThatThrownBy(() -> MaskingUtils.extractLastFour(null))
        .isInstanceOf(InvalidCardNumberException.class)
        .hasMessageContaining("Invalid card number");
  }

  @Test
  void extractLastFour_shorterThanFour_throwsInvalidCardNumberException() {
    assertThatThrownBy(() -> MaskingUtils.extractLastFour("123"))
        .isInstanceOf(InvalidCardNumberException.class)
        .hasMessageContaining("Invalid card number");
  }
}

