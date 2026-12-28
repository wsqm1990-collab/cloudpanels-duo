package os.cloudpanels.cloude;

import android.content.*;
import android.net.*;
import android.net.wifi.*;
import android.os.Build;
import java.util.*;

/** The tablet's Wi-Fi, without going to Android's settings. */
public final class Radio {
  private Radio() {}

  /** A network around. */
  public static final class Spot {
    public final String name;
    public int level;
    public boolean locked, known, on;
    /** A company's network, which asks for more than a password. */
    public boolean hard;
    int id = -1;
    String kind = "";

    Spot(String name) {
      this.name = name;
    }
  }

  private static WifiManager wifi(Context c) {
    return (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
  }

  /** On newer Android an app may not touch this. */
  public static boolean mine() {
    return Build.VERSION.SDK_INT < 29;
  }

  public static boolean on(Context c) {
    try {
      int s = wifi(c).getWifiState();
      return s == WifiManager.WIFI_STATE_ENABLED || s == WifiManager.WIFI_STATE_ENABLING;
    } catch (RuntimeException e) {
      return false;
    }
  }

  public static boolean turn(Context c, boolean yes) {
    try {
      return wifi(c).setWifiEnabled(yes);
    } catch (RuntimeException e) {
      return false;
    }
  }

  private static String plain(String ssid) {
    if (ssid == null || ssid.equals("<unknown ssid>") || ssid.equals("0x")) return "";
    return ssid.length() > 1 && ssid.startsWith("\"") && ssid.endsWith("\"") ? ssid.substring(1, ssid.length() - 1) : ssid;
  }

  /** The network it is on, or an empty text. */
  public static String name(Context c) {
    try {
      NetworkInfo n = ((ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE)).getNetworkInfo(ConnectivityManager.TYPE_WIFI);
      if (n == null || !n.isConnected()) return "";
      String s = plain(wifi(c).getConnectionInfo().getSSID());
      return s.isEmpty() ? T.s("Connected") : s;
    } catch (RuntimeException e) {
      return "";
    }
  }

  /** From 0 to 3, and -1 without a network. */
  public static int level(Context c) {
    if (name(c).isEmpty()) return -1;
    try {
      return WifiManager.calculateSignalLevel(wifi(c).getConnectionInfo().getRssi(), 4);
    } catch (RuntimeException e) {
      return 3;
    }
  }

  public static void look(Context c) {
    try {
      wifi(c).startScan();
    } catch (RuntimeException e) {
      // The list comes later, or stays as it is.
    }
  }

  public static List<Spot> around(Context c) {
    Map<String, Spot> all = new LinkedHashMap<>();
    try {
      WifiManager w = wifi(c);
      String now = name(c);
      List<ScanResult> seen = w.getScanResults();
      if (seen != null)
        for (ScanResult r : seen) {
          if (r.SSID == null || r.SSID.trim().isEmpty()) continue;
          int level = WifiManager.calculateSignalLevel(r.level, 4);
          Spot s = all.get(r.SSID);
          if (s != null) {
            s.level = Math.max(s.level, level);
            continue;
          }
          all.put(r.SSID, s = new Spot(r.SSID));
          s.level = level;
          s.kind = r.capabilities == null ? "" : r.capabilities;
          s.hard = s.kind.contains("EAP");
          s.locked = s.kind.contains("WPA") || s.kind.contains("WEP") || s.hard;
        }
      List<WifiConfiguration> kept = w.getConfiguredNetworks();
      if (kept != null)
        for (WifiConfiguration k : kept) {
          Spot s = all.get(plain(k.SSID));
          if (s == null) continue;
          s.known = true;
          s.id = k.networkId;
        }
      Spot s = all.get(now);
      if (s != null) s.on = true;
    } catch (RuntimeException e) {
      // Nothing to show.
    }
    List<Spot> list = new ArrayList<>(all.values());
    Collections.sort(
        list,
        (a, b) -> a.on != b.on ? (a.on ? -1 : 1) : a.known != b.known ? (a.known ? -1 : 1) : a.level != b.level ? b.level - a.level : a.name.compareToIgnoreCase(b.name));
    return list;
  }

  /** Goes to a network. password: null for one that is open or already known. */
  public static boolean join(Context c, Spot s, String password) {
    try {
      WifiManager w = wifi(c);
      if (password != null || s.id < 0) {
        if (s.id >= 0) w.removeNetwork(s.id);
        WifiConfiguration k = new WifiConfiguration();
        k.SSID = "\"" + s.name + "\"";
        if (!s.locked) k.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
        else if (s.kind.contains("WPA")) k.preSharedKey = password.matches("[0-9a-fA-F]{64}") ? password : "\"" + password + "\"";
        else {
          k.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
          k.allowedAuthAlgorithms.set(WifiConfiguration.AuthAlgorithm.OPEN);
          k.allowedAuthAlgorithms.set(WifiConfiguration.AuthAlgorithm.SHARED);
          int n = password.length();
          k.wepKeys[0] = (n == 10 || n == 26) && password.matches("[0-9a-fA-F]+") ? password : "\"" + password + "\"";
          k.wepTxKeyIndex = 0;
        }
        s.id = w.addNetwork(k);
      }
      if (s.id < 0) return false;
      w.disconnect();
      boolean ok = w.enableNetwork(s.id, true);
      w.saveConfiguration();
      return w.reconnect() && ok;
    } catch (RuntimeException e) {
      return false;
    }
  }

  public static void forget(Context c, Spot s) {
    try {
      WifiManager w = wifi(c);
      if (s.id >= 0) w.removeNetwork(s.id);
      w.saveConfiguration();
      s.id = -1;
      s.known = false;
      // The others may have been put aside while this one was tried.
      List<WifiConfiguration> kept = w.getConfiguredNetworks();
      if (kept != null) for (WifiConfiguration k : kept) w.enableNetwork(k.networkId, false);
    } catch (RuntimeException e) {
      // It stays.
    }
  }

  /** What to listen to while the list is on the screen. */
  public static IntentFilter news() {
    IntentFilter f = new IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION);
    f.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
    f.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
    f.addAction(WifiManager.SUPPLICANT_STATE_CHANGED_ACTION);
    f.addAction(WifiManager.RSSI_CHANGED_ACTION);
    return f;
  }

  /** The password was not the one. */
  public static boolean refused(Intent i) {
    return WifiManager.SUPPLICANT_STATE_CHANGED_ACTION.equals(i.getAction())
        && i.getIntExtra(WifiManager.EXTRA_SUPPLICANT_ERROR, 0) == WifiManager.ERROR_AUTHENTICATING;
  }
}
