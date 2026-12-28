package os.cloudpanels.reader;
import java.net.*; import javax.net.SocketFactory;
/** Só no ensaio: os servidores de mentira, no próprio computador. O app usa src/.../Net.java. */
final class Net {
  static final String HOST = System.getProperty("duo.host", "127.0.0.1"); static final int PORT = Integer.getInteger("duo.port", 8765);
  static final String MEGA = "http://" + HOST + ":" + PORT + "/", SYNC = HOST, SYNC_KEY = "sb_publishable_test"; static final int SYNC_PORT = PORT;
  static HttpURLConnection open(String a) throws Exception { HttpURLConnection c=(HttpURLConnection) new URL(a.replace("https://"+HOST,"http://"+HOST)).openConnection(Proxy.NO_PROXY); c.setConnectTimeout(5000); c.setReadTimeout(20000); c.setInstanceFollowRedirects(false); c.setUseCaches(false); return c; }
  static javax.crypto.Cipher aes(String mode) throws Exception { return javax.crypto.Cipher.getInstance("AES/"+mode+"/NoPadding"); }
  static javax.crypto.Mac mac(String name) throws Exception { return javax.crypto.Mac.getInstance(name); }
  static java.security.MessageDigest digest(String name) throws Exception { return java.security.MessageDigest.getInstance(name); }
  static SocketFactory sockets(){ return SocketFactory.getDefault(); }
  static boolean offline(Throwable e){ return e instanceof SocketException||e instanceof UnknownHostException||e instanceof SocketTimeoutException||e instanceof java.io.EOFException||e instanceof java.io.IOException&&(String.valueOf(e.getMessage()).startsWith("Premature")||"unexpected end of stream".equals(e.getMessage())); }
}
