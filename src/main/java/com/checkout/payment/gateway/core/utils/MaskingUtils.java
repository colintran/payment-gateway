package com.checkout.payment.gateway.core.utils;

import com.checkout.payment.gateway.core.exception.InvalidCardNumberException;

/**
 * Utility class for masking sensitive payment data (PCI-DSS compliance).
 */
public final class MaskingUtils {

  private MaskingUtils() {
    // Utility class – prevent instantiation
  }

  /**
   * Extracts the last four digits of a card number.
   *
   * @param cardNumber the raw card number (full PAN or already-truncated 4-digit value)
   * @return the last four characters of the card number
   * @throws InvalidCardNumberException if cardNumber is null or shorter than 4 characters
   */
  public static String extractLastFour(String cardNumber) {
    if (cardNumber == null || cardNumber.length() < 4) {
      throw new InvalidCardNumberException(
          "Invalid card number: cannot extract last four digits from value of length "
              + (cardNumber == null ? "null" : cardNumber.length()));
    }
    return cardNumber.substring(cardNumber.length() - 4);
  }

  /**
   * Masks all but the last four digits of a card number.
   *
   * @param cardNumber the raw card number
   * @return masked card number, e.g. "***********1234"
   */
  public static String maskCardNumber(String cardNumber) {
    if (cardNumber == null || cardNumber.length() < 4) {
      return "*".repeat(4);
    }
    String lastFourDigits = cardNumber.substring(cardNumber.length() - 4);
    return "*".repeat(cardNumber.length() - 4) + lastFourDigits;
  }

  /**
   * Masks a CVV value completely.
   *
   * @param cvv the raw CVV
   * @return masked CVV, e.g. "***"
   */
  public static String maskCvv(String cvv) {
    if (cvv == null) {
      return "";
    }
    return "*".repeat(cvv.length());
  }
}

