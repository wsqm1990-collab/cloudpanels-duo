package android.os;

public class PowerManager {
  public static final int PARTIAL_WAKE_LOCK = 1;

  public class WakeLock {
    public void acquire() {}

    public void release() {}
  }

  public WakeLock newWakeLock(int k, String n) {
    return new WakeLock();
  }
}
