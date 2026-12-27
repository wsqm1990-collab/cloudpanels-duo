package os.cloudpanels.reader;

import android.content.Context;
import android.security.KeyPairGeneratorSpec;
import android.util.Base64;
import java.io.*;
import java.math.BigInteger;
import java.security.*;
import java.util.*;
import javax.crypto.Cipher;
import javax.security.auth.x500.X500Principal;

// A short folder link fits one RSA block. AndroidKeyStore keeps the private key on the device.
// The app refuses to persist the link if a round trip fails on this device.
final class Vault {
  static final String KEY = "CloudPanelsDuoFolders";

  static KeyStore store() throws Exception {
    KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
    ks.load(null);
    return ks;
  }

  static synchronized String seal(Context app, String uri) throws Exception {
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
    byte[] bytes = uri.getBytes("UTF-8");
    if (bytes.length > 240) throw new IOException();
    String s = Base64.encodeToString(c.doFinal(bytes), Base64.NO_WRAP);
    if (!uri.equals(open(s))) throw new IOException();
    return s;
  }

  static synchronized String open(String s) throws Exception {
    KeyStore ks = store();
    PrivateKey key = (PrivateKey) ks.getKey(KEY, null);
    Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding");
    c.init(Cipher.DECRYPT_MODE, key);
    return Cloud.normalize(new String(c.doFinal(Base64.decode(s, Base64.NO_WRAP)), "UTF-8"));
  }

  static synchronized void clear() {
    try {
      store().deleteEntry(KEY);
    } catch (Exception ignored) {
    }
  }
}
