package cm.josias.payment.application.views;

/** Bounded zero-based page request shared by collection queries. */
public record PageSpec(int page, int size) {
  public static final int DEFAULT_SIZE = 50;
  public static final int MAX_SIZE = 100;

  public PageSpec {
    if (page < 0) {
      throw new IllegalArgumentException("page must be >= 0");
    }
    if (size < 1 || size > MAX_SIZE) {
      throw new IllegalArgumentException("size must be between 1 and " + MAX_SIZE);
    }
  }

  public static PageSpec of(Integer page, Integer size) {
    return new PageSpec(page == null ? 0 : page, size == null ? DEFAULT_SIZE : size);
  }
}
