package os.cloudpanels.reader;

import android.util.Base64;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import javax.net.ssl.*;
import org.json.*;

/** A comic in MEGA: from the link of a file or of a folder, or from his own account. Only reads: no command here writes. */
final class Cloud implements ArchiveIndex.Source {
  private static final Pattern LINK =
      Pattern.compile(
          "^https://(?:www\\.)?mega\\.(?:nz|co\\.nz)/(file|folder)/([A-Za-z0-9_-]{8})#([\\w-]{22}|[\\w-]{43})={0,2}$");
  private static final Pattern HANDLE = Pattern.compile("[a-zA-Z0-9_-]{8}");
  final String share, node, name, dir;
  final byte[] secret;
  private final long length;
  private String transfer;
  /** The request being answered now, so that it can be dropped from another thread. */
  private volatile HttpURLConnection now;
  private volatile int drops, allowed;
  /** How much of the part asked for is here already: for a page that takes long. */
  volatile int got, goal;

  Cloud(String share, String node, String name, String dir, long length, byte[] key) {
    this.share = share;
    this.node = node;
    this.name = name;
    this.dir = dir;
    this.length = length;
    this.secret = key;
  }

  static byte[] unpack(String s) {
    return Base64.decode(s, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
  }

  static String pack(byte[] b) {
    return Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
  }

  /** The same file for another use, with requests of its own. */
  Cloud twin() {
    return new Cloud(share, node, name, dir, length, secret);
  }

  /** What is asked for from here on is wanted, until the next drop(). */
  void ready() {
    allowed = drops;
  }

  /** Stops the request going on, if any: the page is not wanted any more. */
  void drop() {
    drops++;
    final HttpURLConnection c = now;
    if (c == null) return;
    // Closing a secure connection says goodbye over the network: never on the caller's thread.
    Thread t =
        new Thread("drop") {
          public void run() {
            try {
              c.disconnect();
            } catch (RuntimeException ignored) {
            }
          }
        };
    t.start();
  }

  static byte[] runCipher(byte[] key, String mode, byte[] iv, byte[] data) throws Exception {
    Cipher c = Cipher.getInstance("AES/" + mode + "/NoPadding");
    SecretKeySpec k = new SecretKeySpec(key, "AES");
    if (iv == null) c.init(Cipher.DECRYPT_MODE, k);
    else c.init(Cipher.DECRYPT_MODE, k, new IvParameterSpec(iv));
    return c.doFinal(data);
  }

  /** Opens the names in a folder: one of each cipher does for all of them. */
  static final class Titles {
    private final Cipher wrap, attributes;
    private static final IvParameterSpec ZERO = new IvParameterSpec(new byte[16]);

    Titles(byte[] folder) throws Exception {
      wrap = Net.aes("ECB");
      wrap.init(Cipher.DECRYPT_MODE, new SecretKeySpec(folder, "AES"));
      attributes = Net.aes("CBC");
    }

    byte[] key(byte[] wrapped) throws Exception {
      return wrap.doFinal(wrapped);
    }

    String name(String enc, byte[] key) throws Exception {
      attributes.init(Cipher.DECRYPT_MODE, new SecretKeySpec(fileKey(key), "AES"), ZERO);
      return title(attributes.doFinal(unpack(enc)));
    }
  }

  static byte[] fileKey(byte[] material) throws IOException {
    ArchiveIndex.check(material.length == 16 || material.length == 32);
    byte[] k = Arrays.copyOf(material, 16);
    if (material.length == 32) for (int i = 0; i < 16; i++) k[i] ^= material[i + 16];
    return k;
  }

  static String filename(String enc, byte[] key) throws Exception {
    return title(runCipher(fileKey(key), "CBC", new byte[16], unpack(enc)));
  }

  private static String title(byte[] attr) throws Exception {
    String utf = new String(attr, "UTF-8").trim();
    ArchiveIndex.check(utf.startsWith("MEGA{"));
    String n =
        new JSONObject(utf.substring(4)).getString("n").replaceAll("[\\p{Cntrl}/\\\\]", " ").trim();
    ArchiveIndex.check(n.length() > 0 && n.length() < 1024);
    return n;
  }

  static String normalize(String value) throws IOException {
    String uri = value.trim().replace("\ufeff", "");
    if (uri.length() > 540) throw new IOException("link");
    // Copied while looking at something inside the shared folder: the folder itself is what opens.
    uri = uri.replaceFirst("(/folder/[A-Za-z0-9_-]{8}#[A-Za-z0-9_-]{22})/(?:folder|file)/[A-Za-z0-9_-]{8}$", "$1");
    Matcher old =
        Pattern.compile(
                "^https://(?:www[.])?mega[.](?:nz|co[.]nz)/#(F?)!([A-Za-z0-9_-]{8})!([A-Za-z0-9_-]{22}|[A-Za-z0-9_-]{43})$")
            .matcher(uri);
    if (old.matches())
      uri =
          "https://mega.nz/"
              + (old.group(1).isEmpty() ? "file" : "folder")
              + "/"
              + old.group(2)
              + "#"
              + old.group(3);
    Matcher m = LINK.matcher(uri);
    if (!m.matches() || m.group(3).length() != (m.group(1).equals("folder") ? 22 : 43))
      throw new IOException("link");
    return uri;
  }

  /** The same, when it may be a folder of his account too: only for what this app wrote itself. */
  static String known(String uri) throws IOException {
    return Account.mine(uri) ? uri : normalize(uri);
  }

  /** Which files of a folder matter, by their name and size. */
  interface Wanted {
    boolean is(String name, long size);
  }

  static ArrayList<Cloud> list(String raw) throws Exception {
    return list(raw, (n, size) -> valid(n));
  }

  static ArrayList<Cloud> list(String raw, Wanted wanted) throws Exception {
    String uri = known(raw);
    if (Account.mine(uri)) return Account.list(uri.substring(Account.HERE.length()));
    Matcher m = LINK.matcher(uri);
    if (!m.matches()) throw new IOException("link");
    boolean folder = m.group(1).equals("folder");
    String id = m.group(2);
    byte[] key = unpack(m.group(3));
    if (key.length != (folder ? 16 : 32)) throw new IOException("link");
    ArrayList<Cloud> files = new ArrayList<Cloud>();
    if (!folder) {
      JSONObject data = query(null, id, false);
      String n = filename(data.getString("at"), key);
      if (wanted.is(n, data.getLong("s"))) files.add(new Cloud(null, id, n, "MEGA", data.getLong("s"), key));
      return files;
    }
    JSONArray nodes = query(id, null, false).getJSONArray("f");
    return directory(id, key, nodes, wanted);
  }

  static boolean valid(String n) {
    return ArchiveIndex.supported(n);
  }

  static ArrayList<Cloud> directory(String id, byte[] key, JSONArray nodes) throws Exception {
    return directory(id, key, nodes, (n, size) -> valid(n));
  }

  static ArrayList<Cloud> directory(String id, byte[] key, JSONArray nodes, Wanted wanted) throws Exception {
    if (nodes.length() > 20000) throw new IOException("big");
    ArrayList<Cloud> files = new ArrayList<Cloud>();
    Map<String, String> dirs = new HashMap<String, String>(),
        parents = new HashMap<String, String>(),
        paths = new HashMap<String, String>();
    Titles names = new Titles(key);
    for (int pass = 1; pass >= 0; pass--)
      for (int i = 0; i < nodes.length(); i++) {
        JSONObject n = nodes.optJSONObject(i);
        if (n == null || n.optInt("t", -1) != pass) continue;
        String h = n.optString("h"), p = n.optString("p");
        if (!HANDLE.matcher(h).matches()) continue;
        if (pass == 0 && n.optLong("s") <= 0) continue;
        for (String part : n.optString("k").split("/"))
          try {
            byte[] wrapped = unpack(part.substring(part.indexOf(':') + 1));
            if (wrapped.length != (pass == 1 ? 16 : 32)) continue;
            byte[] fk = names.key(wrapped);
            String title = names.name(n.getString("a"), fk);
            if (pass == 1) {
              dirs.put(h, title);
              parents.put(h, p);
            } else if (wanted.is(title, n.optLong("s"))) {
              String location = paths.get(p);
              if (location == null) {
                location = "";
                String up = p;
                for (int j = 0; j < 24 && dirs.containsKey(up) && location.length() < 512; j++) {
                  location = " / " + dirs.get(up) + location;
                  up = parents.get(up);
                }
                paths.put(p, location = "MEGA" + location);
              }
              files.add(new Cloud(id, h, title, location, n.getLong("s"), fk));
            }
            break;
          } catch (Exception ignored) {
          }
      }
    return files;
  }

  /** MEGA asked for its sum, and the tablet is working it out: a wait of up to a minute. */
  static volatile boolean solving;

  private static final java.util.concurrent.atomic.AtomicLong serial =
      new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis() % 1000000000L);

  private static JSONObject query(String folder, String handle, boolean bytes) throws Exception {
    JSONObject request = new JSONObject();
    if (handle == null) request.put("a", "f").put("c", 1).put("ca", 1).put("r", 1);
    else {
      request.put("a", "g").put(folder == null ? "p" : "n", handle);
      if (bytes) request.put("g", 1).put("ssl", 2);
    }
    Object o = ask(folder == null ? "" : folder.equals(Account.MINE) ? "&sid=" + Account.sid() : "&n=" + folder, request, null);
    if (o instanceof JSONObject) return (JSONObject) o;
    throw new IOException("mega");
  }

  /** Reads an answer that is too long to have at once. Gives back the number, when it is only one. */
  interface Taker {
    Integer take(InputStream in) throws Exception;
  }

  /** One request. where: what goes in the address besides its number. */
  static Object ask(String where, JSONObject request, Taker taker) throws Exception {
    // The number stays the same when the request is repeated with the sum: MEGA checks it.
    String path = Net.MEGA + "cs?id=" + serial.incrementAndGet() + where;
    byte[] body = new JSONArray().put(request).toString().getBytes("UTF-8");
    String sum = null;
    for (int i = 0, wait = 400; ; i++, wait *= 2) {
      HttpURLConnection c = Net.open(path);
      try {
        c.setDoOutput(true);
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "application/json");
        if (taker == null) c.setRequestProperty("Accept-Encoding", "identity");
        else c.setReadTimeout(120000); // MEGA puts the whole list together before the first word.
        if (sum != null) c.setRequestProperty("X-Hashcash", sum);
        c.setFixedLengthStreamingMode(body.length);
        try (OutputStream s = c.getOutputStream()) {
          s.write(body);
        }
        int status = c.getResponseCode();
        String challenge = c.getHeaderField("X-Hashcash");
        if (challenge != null && i < 4) {
          final Thread me = Thread.currentThread();
          solving = true;
          try {
            sum = Hashcash.solve(challenge, me::isInterrupted);
          } finally {
            solving = false;
          }
          continue;
        }
        if (status != 200) throw new IOException("http" + status);
        Object result;
        if (taker != null) {
          result = taker.take(c.getInputStream());
          if (result == null) return null;
        } else {
          String reply = new String(ArchiveIndex.read(c.getInputStream(), 8 * ArchiveIndex.MB), "UTF-8");
          Object values = new JSONTokener(reply).nextValue();
          result = values instanceof JSONArray ? ((JSONArray) values).opt(0) : values;
        }
        // To leave, MEGA answers only 0, or 1.
        if (result instanceof JSONObject || result instanceof Number && ((Number) result).intValue() >= 0) return result;
        if (!(result instanceof Number)) throw new IOException("mega");
        // -3 only says that MEGA is busy at this very moment.
        int code = ((Number) result).intValue();
        if (code == -15 && where.startsWith("&sid=")) Account.over = true;
        if (code != -3 || i >= 4) throw new IOException("mega" + code);
      } finally {
        c.disconnect();
      }
      Thread.sleep(wait);
    }
  }

  static void probe() throws Exception {
    HttpURLConnection c = Net.open(Net.MEGA);
    c.setReadTimeout(18000);
    try {
      int status = c.getResponseCode();
      if (status < 200 || status >= 500) throw new IOException("http" + status);
    } finally {
      c.disconnect();
    }
  }

  public long size() {
    return length;
  }

  private Cipher cipher(long block) throws Exception {
    byte[] iv = new byte[16];
    System.arraycopy(secret, 16, iv, 0, 8);
    for (int i = 15; i >= 8; i--) {
      iv[i] = (byte) block;
      block >>>= 8;
    }
    Cipher c = Net.aes("CTR");
    c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(fileKey(secret), "AES"), new IvParameterSpec(iv));
    return c;
  }

  byte[] decodeRange(byte[] packet, long start, int amount) throws Exception {
    int skip = (int) (start % 16);
    ArchiveIndex.check(packet.length == amount + skip);
    byte[] data = cipher(start / 16).doFinal(packet);
    return skip == 0 ? data : Arrays.copyOfRange(data, skip, data.length);
  }

  /** The file's bytes from start on, up to end (not included), given out as they come. */
  interface Sink {
    void take(byte[] b, int n) throws Exception;
  }

  private void flow(long start, long end, Sink sink) throws Exception {
    long at = start - start % 16;
    if (transfer == null) transfer = query(share, node, true).getString("g");
    HttpURLConnection c = Net.open(transfer.replace("http://", "https://") + "/" + at + "-" + (end - 1));
    c.setRequestProperty("Accept-Encoding", "identity");
    now = c;
    try {
      int status = c.getResponseCode();
      if (status != 200 && status != 206) throw new IOException("http" + status);
      Cipher aes = cipher(at / 16);
      byte[] raw = new byte[32768], clear = new byte[32768 + 16];
      int skip = (int) (start - at);
      long left = end - at;
      try (InputStream in = c.getInputStream()) {
        while (left > 0) {
          if (allowed != drops) throw new InterruptedIOException();
          int n = in.read(raw, 0, (int) Math.min(raw.length, left));
          if (n < 0) throw new EOFException();
          left -= n;
          int m = aes.update(raw, 0, n, clear, 0);
          if (skip > 0) {
            int cut = Math.min(skip, m);
            System.arraycopy(clear, cut, clear, 0, m - cut);
            skip -= cut;
            m -= cut;
          }
          if (m > 0) sink.take(clear, m);
        }
      }
    } finally {
      now = null;
      c.disconnect();
    }
  }

  public synchronized byte[] part(long start, int amount) throws Exception {
    ArchiveIndex.check(
        start >= 0 && amount > 0 && amount <= ArchiveIndex.MAX + 65536 && start <= length - amount);
    final byte[] out = new byte[amount];
    final int mine = allowed;
    goal = amount;
    for (int i = 0; ; i++) {
      if (Thread.currentThread().isInterrupted() || mine != drops) throw new InterruptedIOException();
      final int[] at = {0};
      got = 0;
      long began = System.nanoTime();
      try {
        flow(
            start,
            start + amount,
            (b, n) -> {
              System.arraycopy(b, 0, out, at[0], n);
              at[0] += n;
              got = at[0];
            });
        ArchiveIndex.check(at[0] == amount);
        if (amount > 200000) Meter.received(amount, (System.nanoTime() - began) / 1000000);
        return out;
      } catch (IOException e) {
        if (mine != drops) throw new InterruptedIOException();
        transfer = null; // The address lasts for some hours only.
        if (i > 0 || e instanceof SSLException) throw e;
      }
    }
  }

  /** The whole file from start on. A broken connection goes on from where it was. */
  void copy(long start, Sink sink) throws Exception {
    final long[] at = {start};
    final int mine = allowed;
    for (int failures = 0; at[0] < length; ) {
      if (Thread.currentThread().isInterrupted() || mine != drops) throw new InterruptedIOException();
      long before = at[0];
      try {
        flow(
            before,
            length,
            (b, n) -> {
              sink.take(b, n);
              at[0] += n;
            });
      } catch (IOException e) {
        if (mine != drops) throw new InterruptedIOException();
        if ("wifi".equals(e.getMessage())) throw e;
        transfer = null;
        if (at[0] > before) failures = 0;
        if (++failures > 3 || e instanceof SSLException || !Net.offline(e) && failures > 1) throw e;
        Thread.sleep(1500L * failures);
      }
    }
  }
}
