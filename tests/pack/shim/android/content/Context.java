package android.content;

import java.io.File;
import java.util.*;

/** Só no computador: duas pastas e uma memória. */
public class Context {
  private final File dir;
  private final Map<String, SharedPreferences> p = new HashMap<>();

  public Context(File dir) {
    this.dir = dir;
  }

  public static final String POWER_SERVICE = "power", WIFI_SERVICE = "wifi";

  public Object getSystemService(String n) {
    return n.equals(POWER_SERVICE) ? new android.os.PowerManager() : new android.net.wifi.WifiManager();
  }

  public Context getApplicationContext() {
    return this;
  }

  private File at(String n) {
    File f = new File(dir, n);
    f.mkdirs();
    return f;
  }

  public File getCacheDir() {
    return at("cache");
  }

  public File getFilesDir() {
    return at("arquivos");
  }

  public File[] getExternalCacheDirs() {
    return new File[] {at("cartao/cache")};
  }

  public File[] getExternalFilesDirs(String n) {
    return new File[] {at("cartao/" + n)};
  }

  public android.content.res.AssetManager getAssets() {
    return null;
  }

  public SharedPreferences getSharedPreferences(String n, int m) {
    if (!p.containsKey(n)) p.put(n, new SharedPreferences());
    return p.get(n);
  }
}
