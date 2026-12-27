package os.cloudpanels.reader;

import java.io.IOException;
import java.net.*;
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

  static SocketFactory sockets() {
    return SocketFactory.getDefault();
  }

  static boolean offline(Throwable e) {
    return e instanceof SocketException
        || e instanceof UnknownHostException
        || e instanceof SocketTimeoutException
        || e instanceof java.io.EOFException
        || e instanceof IOException && "unexpected end of stream".equals(e.getMessage());
  }
}
