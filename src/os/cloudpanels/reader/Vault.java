package os.cloudpanels.reader;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.KeyPairGeneratorSpec;
import android.util.Base64;
import java.io.*;
import java.math.BigInteger;
import java.security.*;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.*;
import javax.security.auth.x500.X500Principal;

/**
 * What must not lie open on the tablet: links, file keys and the sync session. AndroidKeyStore keeps
 * a private key on the device. A short text fits one block of it (seal, open). Anything longer goes
 * under a second key, itself sealed that way (lock, unlock). Nothing is kept when a round trip fails.
 */
final class Vault {
  static final String KEY = "CloudPanelsDuoFolders";
  private static final String SECOND = "cofre";
  private static byte[] second;

  private Vault() {}

  static KeyStore store() throws Exception {
    KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
    ks.load(null);
    return ks;
  }

  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("shelves", Context.MODE_PRIVATE);
  }

  static synchronized String seal(Context app, String text) throws Exception {
    byte[] bytes = text.getBytes("UTF-8");
    String s = seal(app, bytes);
    if (!Arrays.equals(bytes, unseal(s))) throw new IOException();
    return s;
  }

  static synchronized String open(String s) throws Exception {
    return new String(unseal(s), "UTF-8");
  }

  private static String seal(Context app, byte[] bytes) throws Exception {
    KeyStore ks = store();
    if (!ks.containsAlias(KEY)) {
      Calendar end = Calendar.getInstance();
      end.add(Calendar.YEAR, 20);
      KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA", "AndroidKeyStore");
      KeyPairGeneratorSpec spec =
          new KeyPairGeneratorSpec.Builder(app)
              .setAlias(KEY)
              .setSubject(new X500Principal("CN=CloudPanels Duo"))
              .setSerialNumber(BigInteger.ONE)
              .setKeySize(2048)
              .setStartDate(new Date(System.currentTimeMillis() - 86400000L))
              .setEndDate(end.getTime())
              .build();
      gen.initialize(spec);
      gen.generateKeyPair();
      ks = store();
    }
    Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding");
    c.init(Cipher.ENCRYPT_MODE, ks.getCertificate(KEY).getPublicKey());
    if (bytes.length > 240) throw new IOException();
    return Base64.encodeToString(c.doFinal(bytes), Base64.NO_WRAP);
  }

  private static byte[] unseal(String s) throws Exception {
    PrivateKey key = (PrivateKey) store().getKey(KEY, null);
    if (key == null || s.isEmpty()) throw new IOException("vault");
    Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding");
    c.init(Cipher.DECRYPT_MODE, key);
    return c.doFinal(Base64.decode(s, Base64.NO_WRAP));
  }

  /** 16 bytes to encrypt with and 32 to prove that nothing was changed. */
  private static byte[] second(Context app, boolean make) throws Exception {
    if (second != null) {
      if (make) heal(app);
      return second;
    }
    String kept = prefs(app).getString(SECOND, "");
    if (!kept.isEmpty())
      try {
        byte[] k = unseal(kept);
        if (k.length == 48) return second = k;
      } catch (Exception lost) {
        // The device dropped its key: what was locked is gone, and a new start is needed.
        if (!make) throw lost;
      }
    if (!make) throw new IOException("vault");
    byte[] k = new byte[48];
    new SecureRandom().nextBytes(k);
    String s = seal(app, k);
    if (!Arrays.equals(k, unseal(s)) || !prefs(app).edit().putString(SECOND, s).commit())
      throw new IOException("vault");
    return second = k;
  }

  /**
   * This Android drops every key when the screen lock changes. With the app still open nothing is lost:
   * what it knows is locked again, under a new one. Not on the main thread.
   */
  static synchronized void heal(Context app) {
    try {
      if (second == null && prefs(app).contains(SECOND)) second(app, false);
      if (second != null && !store().containsAlias(KEY)) prefs(app).edit().putString(SECOND, seal(app, second)).commit();
    } catch (Exception later) {
      // Nothing to do but ask for the link again.
    }
  }

  /** Something was locked here, and the device no longer has the key. */
  static boolean lost(Context app) {
    try {
      return !prefs(app).getString(SECOND, "").isEmpty() && !store().containsAlias(KEY);
    } catch (Exception unknown) {
      return false;
    }
  }

  static synchronized byte[] lock(Context app, byte[] data) throws Exception {
    byte[] k = second(app, true), iv = new byte[16];
    new SecureRandom().nextBytes(iv);
    Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
    c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(k, 0, 16, "AES"), new IvParameterSpec(iv));
    byte[] body = c.doFinal(data), out = Arrays.copyOf(iv, 16 + body.length + 32);
    System.arraycopy(body, 0, out, 16, body.length);
    System.arraycopy(proof(k, out, 16 + body.length), 0, out, 16 + body.length, 32);
    return out;
  }

  static synchronized byte[] unlock(Context app, byte[] box) throws Exception {
    if (box.length < 64) throw new IOException("vault");
    byte[] k = second(app, false);
    int n = box.length - 32;
    if (!MessageDigest.isEqual(proof(k, box, n), Arrays.copyOfRange(box, n, box.length)))
      throw new IOException("vault");
    Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
    c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(k, 0, 16, "AES"), new IvParameterSpec(box, 0, 16));
    return c.doFinal(box, 16, n - 16);
  }

  private static byte[] proof(byte[] k, byte[] b, int n) throws Exception {
    Mac m = Mac.getInstance("HmacSHA256");
    m.init(new SecretKeySpec(k, 16, 32, "HmacSHA256"));
    m.update(b, 0, n);
    return m.doFinal();
  }

  static String lockText(Context app, byte[] data) throws Exception {
    return Base64.encodeToString(lock(app, data), Base64.NO_WRAP);
  }

  static byte[] unlockText(Context app, String s) throws Exception {
    return unlock(app, Base64.decode(s, Base64.NO_WRAP));
  }

  static synchronized void clear(Context app) {
    second = null;
    prefs(app).edit().remove(SECOND).commit();
    try {
      store().deleteEntry(KEY);
    } catch (Exception ignored) {
    }
  }
}
