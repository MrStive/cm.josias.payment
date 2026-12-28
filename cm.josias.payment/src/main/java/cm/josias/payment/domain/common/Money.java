package cm.josias.payment.domain.common;

import java.math.BigDecimal;
import java.util.Objects;

/** Exact monetary value backed by {@link BigDecimal} with an ISO currency code. */
public record Money(BigDecimal amount, CurrencyCode currency) {

  private static final int MAX_SCALE = 4;

  public Money {
    Objects.requireNonNull(amount, "amount must not be null");
    Objects.requireNonNull(currency, "currency must not be null");
    BigDecimal normalized = amount.stripTrailingZeros();
    if (normalized.scale() > MAX_SCALE) {
      throw new InvalidAmountException(
          "amount scale must not exceed " + MAX_SCALE + " decimal places");
    }
    amount = normalized.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO : amount;
  }

  public static Money positive(BigDecimal amount, CurrencyCode currency) {
    if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
      throw new InvalidAmountException("amount must be strictly positive");
    }
    return new Money(amount, currency);
  }

  public static Money nonNegative(BigDecimal amount, CurrencyCode currency) {
    if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
      throw new InvalidAmountException("amount must not be negative");
    }
    return new Money(amount, currency);
  }

  public static Money zero(CurrencyCode currency) {
    return new Money(BigDecimal.ZERO, currency);
  }

  public Money add(Money other) {
    requireSameCurrency(other);
    return new Money(this.amount.add(other.amount), this.currency);
  }

  public Money subtract(Money other) {
    requireSameCurrency(other);
    BigDecimal result = this.amount.subtract(other.amount);
    if (result.compareTo(BigDecimal.ZERO) < 0) {
      throw new InvalidAmountException("resulting amount must not be negative");
    }
    return new Money(result, this.currency);
  }

  public boolean isGreaterThan(Money other) {
    requireSameCurrency(other);
    return this.amount.compareTo(other.amount) > 0;
  }

  public boolean isLessThanOrEqualTo(Money other) {
    requireSameCurrency(other);
    return this.amount.compareTo(other.amount) <= 0;
  }

  public boolean equalsAmount(Money other) {
    requireSameCurrency(other);
    return this.amount.compareTo(other.amount) == 0;
  }

  private void requireSameCurrency(Money other) {
    Objects.requireNonNull(other, "other money must not be null");
    if (!this.currency.equals(other.currency)) {
      throw new CurrencyMismatchException(
          "currency mismatch: expected "
              + this.currency.value()
              + " but got "
              + other.currency.value());
    }
  }
}
