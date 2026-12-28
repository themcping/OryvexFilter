package com.muvixo.oryvexfilter;

public class RecoveryTest {
  static void check(boolean value) {
    if (!value) throw new AssertionError();
  }

  public static void main(String[] args) {
    Recovery r = new Recovery();
    check(Recovery.delay(8000, false, false) == 300);
    check(Recovery.delay(6500, true, true) == 0);
    check(Recovery.delay(200, true, false) == 200);
    check(Recovery.delay(0, true, false) == 0);
    check(Recovery.delay(-1, false, false) == 300);
    check(r.retry(-1, "mobile"));
    check(!r.retry(-1, "mobile"));
    check(r.retry(-1, "mobile"));
    check(r.retry(-1, "new"));
    check(!r.retry(2, "new"));
    check(r.retry(-1, "new"));
    check(!r.retry(3, "new"));
    System.out.println("12 recovery and retry checks passed");
  }
}
