package android.net.wifi;

public class WifiManager {
  public static final int WIFI_MODE_FULL = 1;

  public class WifiLock {
    public void acquire() {}

    public void release() {}
  }

  public WifiLock createWifiLock(int k, String n) {
    return new WifiLock();
  }
}
