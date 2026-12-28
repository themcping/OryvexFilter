package com.muvixo.oryvexfilter;

final class Recovery {
  static final long WINDOW = 8000, POLL = 300;
  private String retryKey;

  boolean retry(int score, String key) {
    boolean firstUnknown = score < 0 && !key.equals(retryKey);
    retryKey = firstUnknown ? key : null;
    return firstUnknown;
  }

  static long delay(long remaining, boolean usable, boolean validated) {
    if (usable && (validated || remaining <= 0)) return 0;
    return remaining > 0 ? Math.min(POLL, remaining) : POLL;
  }
}
