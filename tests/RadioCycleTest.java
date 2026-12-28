package com.muvixo.oryvexfilter;

public class RadioCycleTest {
  static class Sim implements RadioCycle.Radio {
    int state, enables, disables, reject;
    boolean interrupt, deny;

    public int state() {
      return state;
    }

    public boolean set(boolean on) {
      if (on) {
        enables++;
        if (deny) return false;
        state = 1;
      } else {
        disables++;
        if (disables <= reject) return false;
        state = 0;
      }
      return true;
    }

    public void pause(long ms) throws InterruptedException {
      if (interrupt && ms > 500) throw new InterruptedException();
    }

    void check(int expected, int on, int off, int finalState) {
      if (RadioCycle.run(this) != expected
          || enables != on
          || disables != off
          || state != finalState) throw new AssertionError();
    }
  }

  public static void main(String[] args) {
    new Sim().check(RadioCycle.OK, 1, 1, 0);
    Sim enabled = new Sim();
    enabled.state = 1;
    enabled.check(RadioCycle.FAILED, 0, 0, 1);
    Sim unknown = new Sim();
    unknown.state = -1;
    unknown.check(RadioCycle.FAILED, 0, 0, -1);
    Sim interrupt = new Sim();
    interrupt.interrupt = true;
    interrupt.check(RadioCycle.FAILED, 1, 1, 0);
    Sim denied = new Sim();
    denied.deny = true;
    denied.check(RadioCycle.FAILED, 1, 1, 0);
    Sim retry = new Sim();
    retry.reject = 2;
    retry.check(RadioCycle.OK, 1, 3, 0);
    Sim failed = new Sim();
    failed.reject = 3;
    failed.check(RadioCycle.CHECK_RADIO, 1, 3, 1);
    System.out.println("7 simulated radio cycle checks passed");
  }
}
