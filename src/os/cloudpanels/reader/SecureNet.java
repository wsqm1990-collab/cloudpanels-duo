package os.cloudpanels.reader;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.security.*;
import java.security.cert.*;
import java.util.*;
import javax.net.ssl.*;
import org.conscrypt.Conscrypt;

/**
 * A dedicated TLS context for MEGA on KitKat. Does not modify global defaults. Uses the platform's
 * X509 chain validator with a small set of current public roots. HttpsURLConnection still performs
 * hostname checks.
 */
final class SecureNet extends SSLSocketFactory {
  private final SSLSocketFactory base;
  private static Context app;
  private static SecureNet instance;

  private static Provider provider;
  private static boolean missing;

  static void init(Context c) {
    app = c.getApplicationContext();
  }

  /** The library that came with the app. Null if this tablet does not load it: Android's own does it. */
  static synchronized Provider provider() {
    if (provider == null && !missing)
      try {
        provider = Conscrypt.newProvider();
      } catch (LinkageError | RuntimeException unavailable) {
        android.util.Log.w("duo", "conscrypt", unavailable);
        missing = true;
      }
    return provider;
  }

  static synchronized SecureNet get() throws Exception {
    if (instance == null) {
      try (InputStream in = app.getAssets().open("public-roots.pem")) {
        instance = new SecureNet(in);
      }
    }
    return instance;
  }

  SecureNet(InputStream in) throws Exception {
    KeyStore anchors = KeyStore.getInstance(KeyStore.getDefaultType());
    anchors.load(null, null);
    int n = 0;
    for (java.security.cert.Certificate cert :
        CertificateFactory.getInstance("X.509").generateCertificates(in))
      anchors.setCertificateEntry("public" + n++, cert);
    if (n < 10) throw new IOException("roots");
    TrustManagerFactory tm =
        TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
    tm.init(anchors);
    SSLContext tls = provider() == null ? SSLContext.getInstance("TLS") : SSLContext.getInstance("TLS", provider());
    tls.init(null, tm.getTrustManagers(), new SecureRandom());
    base = tls.getSocketFactory();
  }

  Socket configure(Socket socket, String host) throws IOException {
    SSLSocket ssl = (SSLSocket) socket;
    if (provider() == null) {
      ssl.setEnabledProtocols(new String[] {"TLSv1.2"});
      if (host != null)
        try {
          ssl.getClass().getMethod("setHostname", String.class).invoke(ssl, host);
        } catch (Exception without) {
          // The connection may still be accepted without the name.
        }
      return ssl;
    }
    if (host != null && Conscrypt.isConscrypt(ssl)) Conscrypt.setHostname(ssl, host);
    ssl.setEnabledProtocols(new String[] {"TLSv1.2", "TLSv1.3"});
    return ssl;
  }

  public String[] getDefaultCipherSuites() {
    return base.getDefaultCipherSuites();
  }

  public String[] getSupportedCipherSuites() {
    return base.getSupportedCipherSuites();
  }

  public Socket createSocket() throws IOException {
    return configure(base.createSocket(), null);
  }

  public Socket createSocket(Socket s, String h, int p, boolean a) throws IOException {
    return configure(base.createSocket(s, h, p, a), h);
  }

  public Socket createSocket(String h, int p) throws IOException {
    return configure(base.createSocket(h, p), h);
  }

  public Socket createSocket(String h, int p, InetAddress l, int i) throws IOException {
    return configure(base.createSocket(h, p, l, i), h);
  }

  public Socket createSocket(InetAddress a, int p) throws IOException {
    return configure(base.createSocket(a, p), null);
  }

  public Socket createSocket(InetAddress a, int p, InetAddress l, int i) throws IOException {
    return configure(base.createSocket(a, p, l, i), null);
  }
}
