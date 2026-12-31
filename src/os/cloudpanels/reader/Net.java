package os.cloudpanels.reader;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import java.io.IOException;
import java.net.*;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.net.SocketFactory;
import javax.net.ssl.HttpsURLConnection;
import os.cloudpanels.cloude.Thrift;

/** The services the app talks to, and nothing else: MEGA, the owner's sync account, with his own key his assistant, Wikipedia, and the public covers of games. */
final class Net {
  static final String MEGA = "https://g.api.mega.co.nz/";

  /** Both are public by design, as in the iPad app: each account can only see its own list. */
  static final String SYNC = "vtjjibsllcwfamixdfnk.supabase.co",
      SYNC_KEY = "sb_publishable_RdM8yKZDH2syfddg2rTrVA_2WkaIRVy";

  static final int SYNC_PORT = 443;

  private Net() {}

  static HttpURLConnection open(String address) throws Exception {
    URL url = new URL(address);
    String host = url.getHost().toLowerCase(Locale.US);
    ArchiveIndex.check(
        url.getProtocol().equals("https")
            && url.getUserInfo() == null
            && (host.endsWith(".mega.co.nz") || host.endsWith(".mega.nz")));
    Thrift.reach();
    HttpsURLConnection c = (HttpsURLConnection) url.openConnection();
    if (Build.VERSION.SDK_INT < 24) c.setSSLSocketFactory(SecureNet.get());
    c.setConnectTimeout(12000);
    c.setReadTimeout(38000);
    c.setInstanceFollowRedirects(false);
    c.setUseCaches(false);
    return c;
  }

  static HttpURLConnection oracle() throws Exception {
    Thrift.reach();
    HttpsURLConnection c = (HttpsURLConnection) new URL("https://api.anthropic.com/v1/messages").openConnection();
    if (Build.VERSION.SDK_INT < 24) c.setSSLSocketFactory(SecureNet.get());
    c.setConnectTimeout(15000);
    c.setReadTimeout(240000); // It thinks before it answers.
    c.setInstanceFollowRedirects(false);
    c.setUseCaches(false);
    c.setDoOutput(true);
    c.setRequestProperty("content-type", "application/json");
    c.setRequestProperty("anthropic-version", "2023-06-01");
    return c;
  }

  /** An article of Wikipedia: only its name, or the words looked for, go in the address. */
  static HttpURLConnection wiki(String address) throws Exception {
    ArchiveIndex.check(address.startsWith("https://en.wikipedia.org/w/api.php?"));
    Thrift.reach();
    HttpsURLConnection c = (HttpsURLConnection) new URL(address).openConnection();
    if (Build.VERSION.SDK_INT < 24) c.setSSLSocketFactory(SecureNet.get());
    c.setConnectTimeout(8000);
    c.setReadTimeout(12000);
    c.setInstanceFollowRedirects(false);
    c.setUseCaches(false);
    c.setRequestProperty("User-Agent", "CLOUDE-OS (comic reader for Android)");
    return c;
  }

  /** A picture of the public collection of covers. place: the site of the collection, or the project that keeps it. */
  static HttpURLConnection poster(int place, String library, String name) throws Exception {
    Thrift.reach();
    String at = place == 0 ? "https://thumbnails.libretro.com/" + Uri.encode(library) : "https://raw.githubusercontent.com/libretro-thumbnails/" + Uri.encode(library.replace(' ', '_')) + "/master";
    HttpsURLConnection c = (HttpsURLConnection) new URL(at + "/Named_Boxarts/" + Uri.encode(name) + ".png").openConnection();
    if (Build.VERSION.SDK_INT < 24) c.setSSLSocketFactory(SecureNet.get());
    c.setConnectTimeout(12000);
    c.setReadTimeout(30000);
    c.setInstanceFollowRedirects(false);
    c.setUseCaches(false);
    c.setRequestProperty("User-Agent", "CLOUDE-OS");
    c.setRequestProperty("Accept-Encoding", "identity");
    return c;
  }

  /** AES by the library that came with the app, much faster than this Android's own. */
  static Cipher aes(String mode) throws Exception {
    try {
      java.security.Provider ours = SecureNet.provider();
      if (ours != null) return Cipher.getInstance("AES/" + mode + "/NoPadding", ours);
    } catch (GeneralSecurityException | LinkageError without) {
      // Android's own, then.
    }
    return Cipher.getInstance("AES/" + mode + "/NoPadding");
  }

  static Mac mac(String name) throws Exception {
    try {
      java.security.Provider ours = SecureNet.provider();
      if (ours != null) return Mac.getInstance(name, ours);
    } catch (GeneralSecurityException | LinkageError without) {
      // Android's own, then.
    }
    return Mac.getInstance(name);
  }

  static MessageDigest digest(String name) throws Exception {
    try {
      java.security.Provider ours = SecureNet.provider();
      if (ours != null) return MessageDigest.getInstance(name, ours);
    } catch (GeneralSecurityException | LinkageError without) {
      // Android's own, then.
    }
    return MessageDigest.getInstance(name);
  }

  static SocketFactory sockets() throws Exception {
    return SecureNet.get();
  }

  /** Wi-Fi, not the phone company's data: this tablet also takes a chip. */
  static boolean free(Context c) {
    ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
    NetworkInfo n = m.getActiveNetworkInfo();
    return n == null || !n.isConnected() || n.getType() != ConnectivityManager.TYPE_MOBILE;
  }

  static boolean online(Context c) {
    ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
    NetworkInfo n = m.getActiveNetworkInfo();
    return n != null && n.isConnected();
  }

  /** Whether what went wrong is the connection, so that trying again later makes sense. */
  static boolean offline(Throwable e) {
    return e instanceof SocketException
        || e instanceof UnknownHostException
        || e instanceof SocketTimeoutException
        || e instanceof java.io.EOFException
        || e instanceof IOException && "unexpected end of stream".equals(e.getMessage());
  }
}
