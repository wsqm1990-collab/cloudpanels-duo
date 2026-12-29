package os.cloudpanels.reader;

import android.content.Context;
import java.io.*;
import java.net.HttpURLConnection;

/** The covers of the games, from the collection that volunteers keep in public for libretro. Only the name of a picture leaves the tablet. */
public final class Posters {
  private static final int MOST = 6 << 20;

  private Posters() {}

  public static boolean online(Context c) {
    SecureNet.init(c);
    return Net.online(c);
  }

  /** Connected, and not by the phone company. */
  public static boolean ready(Context c) {
    return online(c) && Net.free(c);
  }

  /** library: which console; name: as the collection calls the picture. Null: it does not have it. */
  public static byte[] cover(String library, String name) throws Exception {
    Exception bad = null;
    boolean none = false;
    for (int place = 0; place < 2; place++)
      try {
        byte[] b = from(place, library, name);
        if (b != null) return b;
        none = true;
      } catch (Exception e) {
        // The other place may have it. Which cover it was does not go to the record.
        android.util.Log.w("duo", "capas, lugar " + place + ": " + e);
        bad = e;
      }
    if (none) return null;
    throw bad;
  }

  private static byte[] from(int place, String library, String name) throws Exception {
    for (int hop = 0; hop < 4; hop++) {
      byte[] b = get(place, library, name);
      if (b == null) return null;
      if (b.length > 100 && (b[0] & 255) == 0x89 && b[1] == 'P') return b;
      // In the second place, one that is the same as another is only the name of the other.
      String s = b.length > 500 ? "" : new String(b, "UTF-8").trim();
      if (!s.endsWith(".png")) break;
      name = s.substring(s.lastIndexOf('/') + 1, s.length() - 4);
    }
    throw new IOException("picture");
  }

  private static byte[] get(int place, String library, String name) throws Exception {
    HttpURLConnection h = Net.poster(place, library, name);
    try {
      int code = h.getResponseCode();
      if (code == 404) return null;
      if (code != 200) throw new IOException("http" + code);
      ByteArrayOutputStream o = new ByteArrayOutputStream(1 << 16);
      try (InputStream in = h.getInputStream()) {
        byte[] b = new byte[1 << 14];
        for (int n; (n = in.read(b)) > 0; ) {
          o.write(b, 0, n);
          if (o.size() > MOST) throw new IOException("size");
        }
      }
      return o.toByteArray();
    } finally {
      h.disconnect();
    }
  }

  /** Whether what went wrong is the connection. */
  public static boolean offline(Throwable e) {
    return Net.offline(e);
  }
}
