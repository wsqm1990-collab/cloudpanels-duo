package os.cloudpanels.reader;

import java.io.*;
import java.net.*;
import java.text.*;
import java.util.*;
import javax.net.SocketFactory;
import javax.net.ssl.*;
import org.json.*;

/**
 * Reading places shared with the owner's other devices through the CloudPanels sync account, in the
 * same document the iPad app writes (cloud-sync.js, v 1). Only reading places are changed here:
 * collections, and the places of comics this tablet does not have, go back exactly as they came.
 */
final class Sync {
  private static final String ROWS = "/rest/v1/cloudpanels_sync";
  private static final int TRIES = 3, MAX = 12 * 1024 * 1024;

  /** code: LOGIN, SIGNED_OUT, BUSY, NETWORK or CONFLICT. */
  static final class Fail extends IOException {
    final String code;

    Fail(String code) {
      super(code);
      this.code = code;
    }
  }

  /** Keeps the session between uses (encrypted on the tablet). The password is never kept. */
  interface Keep {
    String load();

    void save(String refresh) throws Exception;

    /** The shared list as it is, just before this tablet writes in it. */
    void before(String list) throws Exception;

    /** The collections in the shared list, only to be looked at. */
    void collections(JSONObject shared);
  }

  /** A comic on this tablet: its MEGA key, and its file name and size. id: what it is called here. */
  static final class Item {
    final String key, name, id;
    final long size;

    Item(String key, String name, long size) {
      this(key, name, size, key);
    }

    Item(String key, String name, long size, String id) {
      this.key = key;
      this.name = name;
      this.size = size;
      this.id = id;
    }

    String file() {
      return name + '\u0000' + size;
    }
  }

  /** page and panel start at zero. at: this tablet's clock, in milliseconds. */
  static final class Place {
    int page, panel, count = 1;
    boolean whole;
    String status = "reading";
    long at;
  }

  interface Shelf {
    Place get(Item item);

    void put(Item item, Place place);
  }

  /** Every comic on this tablet. Asked for only when there is something to look for. */
  interface Comics {
    List<Item> all() throws Exception;
  }

  static final class Result {
    int taken, sent;
    /** Where another device went on to in the comic that is open here. */
    Place ahead;
  }

  private final String host, apikey;
  private final int port;
  private final SocketFactory sockets;
  private final Keep keep;
  private String access;
  private long accessEnds;
  /** What the service's clock says minus what this tablet's says: an old tablet may be years off. */
  private long drift;

  /** The shared list as last seen: while its number is the same, there is nothing new in it. */
  long seen = -1;

  Sync(String host, int port, String apikey, SocketFactory sockets, Keep keep) {
    this.host = host;
    this.port = port;
    this.apikey = apikey;
    this.sockets = sockets;
    this.keep = keep;
  }

  boolean signedIn() {
    String s = keep.load();
    return s != null && s.length() > 0;
  }

  synchronized void signIn(String email, String password) throws Exception {
    JSONObject body = new JSONObject().put("email", email.trim()).put("password", password);
    session(call("POST", "/auth/v1/token?grant_type=password", null, body.toString(), false));
    seen = -1;
  }

  synchronized void signOut() throws Exception {
    String token = access;
    access = null;
    seen = -1;
    keep.save("");
    if (token == null) return;
    try {
      call("POST", "/auth/v1/logout?scope=local", token, null, false); // Only here: not on the iPad.
    } catch (Exception offline) {
      // This tablet has forgotten it anyway.
    }
  }

  /** Whether the service answers, without signing in or sending anything. */
  void probe() throws Exception {
    call("GET", "/auth/v1/health", null, null, false);
  }

  private void session(String reply) throws Exception {
    JSONObject o = new JSONObject(reply);
    String fresh = o.optString("refresh_token"), token = o.optString("access_token");
    if (fresh.length() == 0 || token.length() == 0) throw new Fail("NETWORK");
    keep.save(fresh); // First of all: the one before works only once.
    access = token;
    accessEnds = System.currentTimeMillis() + Math.max(60, o.optInt("expires_in", 3600)) * 1000L;
  }

  private String token() throws Exception {
    if (access != null && accessEnds - 60000 > System.currentTimeMillis()) return access;
    String refresh = keep.load();
    if (refresh == null || refresh.length() == 0) throw new Fail("SIGNED_OUT");
    try {
      String body = new JSONObject().put("refresh_token", refresh).toString();
      session(call("POST", "/auth/v1/token?grant_type=refresh_token", null, body, false));
    } catch (Fail e) {
      if (!e.code.equals("LOGIN") && !e.code.equals("SIGNED_OUT")) throw e;
      signOut();
      throw new Fail("SIGNED_OUT");
    }
    return access;
  }

  /**
   * Takes the newer places of the other devices, then sends this tablet's newer ones. open: the id of
   * the comic in the reader, never moved from outside. changed: false when nothing was read here since the
   * last time, so an unchanged list costs a few bytes. give: false to only take.
   */
  synchronized Result run(Comics comics, Shelf shelf, String open, boolean changed, boolean give)
      throws Exception {
    Result out = new Result();
    List<Item> items = null;
    for (int attempt = 1; ; attempt++) {
      if (attempt == 1 && seen >= 0 && !changed && revision("revision") == seen) return out;
      JSONArray rows = new JSONArray(call("GET", ROWS + "?select=data,revision", token(), null, false));
      JSONObject row = rows.optJSONObject(0);
      long revision = row == null ? -1 : row.optLong("revision", 1);
      JSONObject doc = row == null ? null : row.optJSONObject("data");
      if (doc == null) doc = new JSONObject();
      if (doc.length() > 0 && doc.optInt("v") != 1) throw new Fail("NETWORK"); // A newer format: hands off.
      if (row != null && give) keep.before(doc.toString());
      doc.put("v", 1);
      JSONObject progress = doc.optJSONObject("progress");
      if (progress == null) doc.put("progress", progress = new JSONObject());
      keep.collections(doc.optJSONObject("collections"));
      if (items == null) items = comics.all();
      out.taken += take(progress, items, shelf, open, out);
      int sending = give ? send(progress, items, shelf) : 0;
      // A place left out because its comic is open must be looked at again.
      if (sending == 0) {
        seen = out.ahead == null ? revision : -1;
        return out;
      }
      try {
        seen = push(doc, revision);
        if (out.ahead != null) seen = -1;
        out.sent += sending;
        return out;
      } catch (Fail e) {
        seen = -1;
        if (!e.code.equals("CONFLICT") || attempt >= TRIES) throw e;
      }
    }
  }

  private long revision(String field) throws Exception {
    JSONObject row =
        new JSONArray(call("GET", ROWS + "?select=" + field, token(), null, false)).optJSONObject(0);
    return row == null ? -1 : row.optLong("revision", 1);
  }

  private long push(JSONObject doc, long revision) throws Exception {
    JSONObject body = new JSONObject().put("data", doc);
    String reply;
    if (revision < 0) reply = call("POST", ROWS + "?select=revision", token(), body.toString(), true);
    else {
      body.put("revision", revision + 1).put("updated_at", iso(now()));
      String path = ROWS + "?revision=eq." + revision + "&select=revision";
      reply = call("PATCH", path, token(), body.toString(), true);
    }
    JSONObject row = new JSONArray(reply).optJSONObject(0);
    if (row == null) throw new Fail("CONFLICT"); // Another device saved in between.
    return row.optLong("revision", revision + 1);
  }

  // ---- The shared list -------------------------------------------------------

  private int take(JSONObject progress, List<Item> items, Shelf shelf, String open, Result out) {
    Map<String, Item> byKey = new HashMap<>(), byFile = new HashMap<>();
    for (Item i : items) {
      byKey.put(i.key, i);
      byFile.put(i.file(), byFile.containsKey(i.file()) ? null : i); // The same file twice: never guess.
    }
    Map<Item, JSONObject> best = new LinkedHashMap<>();
    for (Iterator<String> keys = progress.keys(); keys.hasNext(); ) {
      String key = keys.next();
      JSONObject e = progress.optJSONObject(key);
      if (e == null) continue;
      Item i = byKey.get(key);
      if (i == null) i = byFile.get(file(e));
      if (i == null) continue;
      JSONObject other = best.get(i);
      if (other == null || newer(e.optString("updatedAt"), other.optString("updatedAt"))) best.put(i, e);
    }
    int n = 0;
    for (Map.Entry<Item, JSONObject> pair : best.entrySet()) {
      JSONObject e = pair.getValue();
      Place mine = shelf.get(pair.getKey());
      String at = e.optString("updatedAt");
      if (!newer(at, mine == null ? "" : iso(mine.at + drift))) continue;
      long time = millis(at);
      if (time < 0) continue;
      Place p = new Place();
      p.count = bound(e.optInt("pageCount", 1), 1, 100000);
      p.page = bound(e.optInt("page"), 0, p.count - 1);
      p.panel = bound(e.optInt("panel"), 0, 500);
      p.whole = e.optBoolean("overview");
      String status = e.optString("status");
      p.status = status.equals("finished") || status.equals("unread") ? status : "reading";
      p.at = time - drift;
      if (pair.getKey().id.equals(open)) {
        out.ahead = p; // The page being read is not taken from under the reader's eyes.
        continue;
      }
      shelf.put(pair.getKey(), p);
      n++;
    }
    return n;
  }

  private int send(JSONObject progress, List<Item> items, Shelf shelf) throws JSONException {
    Map<String, String> files = new HashMap<>();
    for (Iterator<String> keys = progress.keys(); keys.hasNext(); ) {
      String key = keys.next();
      JSONObject e = progress.optJSONObject(key);
      if (e != null && !files.containsKey(file(e))) files.put(file(e), key);
    }
    int n = 0;
    for (Item i : items) {
      Place p = shelf.get(i);
      if (p == null || p.at <= 0) continue;
      String key = i.key;
      if (progress.optJSONObject(key) == null && files.containsKey(i.file())) key = files.get(i.file());
      JSONObject old = progress.optJSONObject(key);
      String at = iso(Math.min(p.at + drift, now()));
      if (old != null && !newer(at, old.optString("updatedAt"))) continue;
      progress.put(
          key,
          new JSONObject()
              .put("page", p.page)
              .put("panel", p.panel)
              .put("pageCount", p.count)
              .put("overview", p.whole)
              .put("status", p.status)
              .put("updatedAt", at)
              .put("name", i.name)
              .put("size", i.size));
      files.put(i.file(), key);
      n++;
    }
    return n;
  }

  private static String file(JSONObject e) {
    return e.optString("name") + '\u0000' + e.optLong("size", -1);
  }

  private static int bound(int v, int lo, int hi) {
    return Math.max(lo, Math.min(hi, v));
  }

  // Times are compared as text, like the iPad app does, so they must have its exact shape.
  private static boolean newer(String a, String b) {
    return a.length() > 0 && a.compareTo(b) > 0;
  }

  private static SimpleDateFormat shape() {
    SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
    f.setTimeZone(TimeZone.getTimeZone("UTC"));
    f.setLenient(false);
    return f;
  }

  static String iso(long ms) {
    return shape().format(new Date(ms));
  }

  static long millis(String s) {
    try {
      return shape().parse(s).getTime();
    } catch (ParseException e) {
      return -1;
    }
  }

  private long now() {
    return System.currentTimeMillis() + drift;
  }

  // ---- The connection --------------------------------------------------------
  // Written on the socket itself: Android 4.4's HttpURLConnection may refuse PATCH.

  private String call(String method, String path, String token, String body, boolean row)
      throws Exception {
    byte[] data = body == null ? null : body.getBytes("UTF-8");
    StringBuilder head = new StringBuilder(method + " " + path + " HTTP/1.1\r\n");
    head.append("Host: ").append(host).append(port == 443 ? "" : ":" + port).append("\r\n");
    head.append("apikey: ").append(apikey).append("\r\n");
    if (token != null) head.append("Authorization: Bearer ").append(token).append("\r\n");
    if (row) head.append("Prefer: return=representation\r\n");
    if (data != null)
      head.append("Content-Type: application/json\r\nContent-Length: " + data.length + "\r\n");
    head.append("Accept: application/json\r\nAccept-Encoding: identity\r\nConnection: close\r\n\r\n");
    int status;
    String text;
    Socket plain = new Socket();
    try {
      plain.setSoTimeout(30000);
      plain.connect(new InetSocketAddress(host, port), 12000);
    } catch (IOException e) {
      plain.close();
      throw e;
    }
    boolean secure = sockets instanceof SSLSocketFactory;
    // Made over the other one so that the service is told, from the start, which address is wanted.
    try (Socket s = secure ? ((SSLSocketFactory) sockets).createSocket(plain, host, port, true) : plain) {
      if (secure) {
        SSLSocket tls = (SSLSocket) s;
        tls.startHandshake();
        if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host, tls.getSession()))
          throw new SSLPeerUnverifiedException(host);
      }
      OutputStream o = s.getOutputStream();
      o.write(head.toString().getBytes("ISO-8859-1"));
      if (data != null) o.write(data);
      o.flush();
      InputStream in = new BufferedInputStream(s.getInputStream(), 16384);
      status = Integer.parseInt(line(in).split(" ")[1]);
      long length = -1;
      boolean chunked = false;
      for (String h; (h = line(in)).length() > 0; ) {
        int colon = h.indexOf(':');
        if (colon < 0) continue;
        String name = h.substring(0, colon).trim().toLowerCase(Locale.US);
        String value = h.substring(colon + 1).trim();
        if (name.equals("content-length")) length = Long.parseLong(value);
        if (name.equals("transfer-encoding")) chunked = value.toLowerCase(Locale.US).contains("chunked");
        if (name.equals("date")) clock(value);
      }
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      if (chunked) {
        for (int n; (n = Integer.parseInt(line(in).split(";")[0].trim(), 16)) > 0; line(in)) pour(in, out, n);
      } else if (length != 0) pour(in, out, length);
      text = out.toString("UTF-8");
    }
    if (status >= 200 && status < 300) return text;
    if (status == 409) throw new Fail("CONFLICT");
    if (status == 429) throw new Fail("BUSY");
    if (status == 400 && path.startsWith("/auth/")) throw new Fail("LOGIN");
    if (status == 401 || status == 403) {
      access = null;
      throw new Fail("SIGNED_OUT");
    }
    throw new Fail("NETWORK");
  }

  private void clock(String date) {
    try {
      SimpleDateFormat f = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US);
      long gap = f.parse(date).getTime() - System.currentTimeMillis();
      drift = Math.abs(gap) < 5000 ? 0 : gap; // The header has whole seconds only.
    } catch (ParseException ignored) {
    }
  }

  private static String line(InputStream in) throws IOException {
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    for (int c; (c = in.read()) != '\n'; ) {
      if (c < 0 || b.size() > 16384) throw new EOFException();
      if (c != '\r') b.write(c);
    }
    return b.toString("ISO-8859-1");
  }

  /** n bytes, or everything there is when n is -1. */
  private static void pour(InputStream in, ByteArrayOutputStream out, long n) throws IOException {
    byte[] buf = new byte[16384];
    while (n != 0) {
      int got = in.read(buf, 0, n < 0 ? buf.length : (int) Math.min(buf.length, n));
      if (got < 0) {
        if (n < 0) return;
        throw new EOFException();
      }
      if (out.size() + got > MAX) throw new IOException("size");
      out.write(buf, 0, got);
      if (n > 0) n -= got;
    }
  }
}
