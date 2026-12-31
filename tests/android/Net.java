package os.cloudpanels.reader;

import java.io.IOException;
import java.net.*;
import java.security.GeneralSecurityException;
import javax.crypto.Cipher;
import javax.net.SocketFactory;

/** Só no ensaio: os servidores de mentira, no computador que roda o emulador. */
final class Net {
  static final String HOST = "10.0.2.2";
  static final int SYNC_PORT = 8765;
  static final String MEGA = "http://" + HOST + ":" + SYNC_PORT + "/", SYNC = HOST, SYNC_KEY = "sb_publishable_test";

  static HttpURLConnection open(String address) throws Exception {
    HttpURLConnection c =
        (HttpURLConnection) new URL(address.replace("https://" + HOST, "http://" + HOST)).openConnection();
    c.setConnectTimeout(5000);
    c.setReadTimeout(20000);
    c.setInstanceFollowRedirects(false);
    c.setUseCaches(false);
    return c;
  }

  static HttpURLConnection oracle() throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL("http://" + HOST + ":" + SYNC_PORT + "/ia").openConnection();
    c.setConnectTimeout(5000);
    c.setReadTimeout(90000);
    c.setDoOutput(true);
    c.setRequestProperty("content-type", "application/json");
    return c;
  }

  /** A enciclopédia de mentira. */
  static HttpURLConnection wiki(String address) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(address.replace("https://en.wikipedia.org/w/api.php", "http://" + HOST + ":" + SYNC_PORT + "/wiki")).openConnection();
    c.setConnectTimeout(5000);
    c.setReadTimeout(12000);
    c.setUseCaches(false);
    return c;
  }

  /** As capas de ensaio, que o próprio ensaio desenha. */
  static HttpURLConnection poster(int place, String library, String name) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL("http://" + HOST + ":" + SYNC_PORT + "/capas/" + place + "/" + android.net.Uri.encode(library) + "/" + android.net.Uri.encode(name) + ".png").openConnection();
    c.setConnectTimeout(5000);
    c.setReadTimeout(20000);
    c.setUseCaches(false);
    return c;
  }

  static Cipher aes(String mode) throws Exception {
    try {
      return Cipher.getInstance("AES/" + mode + "/NoPadding", SecureNet.provider());
    } catch (GeneralSecurityException | LinkageError e) {
      android.util.Log.w("duo", "AES do Android para " + mode);
      return Cipher.getInstance("AES/" + mode + "/NoPadding");
    }
  }

  static javax.crypto.Mac mac(String name) throws Exception {
    try {
      return javax.crypto.Mac.getInstance(name, SecureNet.provider());
    } catch (GeneralSecurityException | LinkageError e) {
      android.util.Log.w("duo", "HMAC do Android");
      return javax.crypto.Mac.getInstance(name);
    }
  }

  static java.security.MessageDigest digest(String name) throws Exception {
    return java.security.MessageDigest.getInstance(name, SecureNet.provider());
  }

  static SocketFactory sockets() {
    return SocketFactory.getDefault();
  }

  static boolean online(android.content.Context c) {
    return true;
  }

  static boolean free(android.content.Context c) {
    return !new java.io.File("/data/local/tmp/chip").exists(); // O emulador se apresenta como rede de celular: só quando o ensaio quer.
  }

  static boolean offline(Throwable e) {
    return e instanceof SocketException
        || e instanceof UnknownHostException
        || e instanceof SocketTimeoutException
        || e instanceof java.io.EOFException
        || e instanceof IOException && "unexpected end of stream".equals(e.getMessage());
  }
}
