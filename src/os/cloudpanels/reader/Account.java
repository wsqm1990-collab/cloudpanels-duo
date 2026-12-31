package os.cloudpanels.reader;

import java.io.*;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.util.*;
import java.util.regex.Pattern;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.json.*;
import os.cloudpanels.cloude.T;

/**
 * His own MEGA, opened with the e-mail and the password, as in the CloudPanels of the iPad. The password is used
 * once, here, to work out a key, and is not kept: what stays, locked, is the session. Only reads: there is nothing in
 * this app that writes to MEGA.
 */
final class Account {
  /** Where a file of the account says it comes from, in the place of the code of a shared folder. */
  static final String MINE = "@conta";
  /** What a folder of the account has in the place of a link. */
  static final String HERE = "conta:";
  private static final Pattern FOLDER = Pattern.compile("conta:[A-Za-z0-9_-]{8}");
  static final String TOP = T.s("My MEGA");

  /** What is left of having entered. */
  private static final class Session {
    final byte[] key;
    final String sid, email;

    Session(byte[] key, String sid, String email) {
      this.key = key;
      this.sid = sid;
      this.email = email;
    }
  }

  /** The place where things stay locked. Null when there is nothing there. */
  interface Safe {
    byte[] read(String what) throws Exception;

    void write(String what, byte[] data) throws Exception;

    void drop(String what);
  }

  /** The long sum of the password, done by something faster than Java. */
  interface Sum {
    byte[] of(byte[] password, byte[] salt, int turns);
  }

  private static final String SESSION = "conta-mega", TREE = "conta-pastas";
  private static final int TURNS = 100000;
  private static final Object door = new Object();
  private static Safe safe;
  private static Sum sum;
  private static Session session;
  private static boolean looked;
  /** MEGA ended the session: he has to enter again. */
  static volatile boolean over;
  /** How many things of the account went by, while the whole list comes. */
  static volatile int passed;

  private Account() {}

  static void start(Safe s, Sum fast) {
    synchronized (door) {
      safe = s;
      sum = fast;
    }
  }

  /** Whether this is a folder of the account, and not a link. */
  static boolean mine(String uri) {
    return uri != null && FOLDER.matcher(uri).matches();
  }

  // ---- The session --------------------------------------------------------------------------------

  private static Session session() throws IOException {
    synchronized (door) {
      if (session != null) return session;
      byte[] b = null;
      try {
        b = safe == null ? null : safe.read(SESSION);
      } catch (Exception lost) {
        throw new IOException("conta");
      }
      if (b == null) throw new IOException("conta");
      try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(b))) {
        ArchiveIndex.check(in.readByte() == 1);
        byte[] key = new byte[16];
        in.readFully(key);
        return session = new Session(key, in.readUTF(), in.readUTF());
      }
    }
  }

  static String sid() throws IOException {
    return session().sid;
  }

  /** The e-mail of the account that is open here. Null: none. Not on the main thread the first time. */
  static String email() {
    try {
      return session().email;
    } catch (IOException none) {
      return null;
    }
  }

  /**
   * code: the six numbers, for who uses two steps. Empty at first: MEGA says when it wants them. False: it is open, but
   * could not be kept for the next time.
   */
  static boolean enter(String email, String password, String code) throws Exception {
    String who = email.trim().toLowerCase(Locale.US);
    byte[] secret = password.getBytes("UTF-8");
    if (who.indexOf('@') < 1 || secret.length == 0) throw new IOException("mega-9");
    JSONObject first = object(Cloud.ask("", new JSONObject().put("a", "us0").put("user", who), null));
    byte[] key, proof;
    int kind = first.optInt("v");
    if (kind == 2) {
      byte[] both = stretch(secret, Cloud.unpack(first.getString("s")));
      key = Arrays.copyOf(both, 16);
      proof = Arrays.copyOfRange(both, 16, 32);
    } else if (kind == 1) {
      key = old(secret);
      proof = seal(who.getBytes("UTF-8"), key);
    } else throw new IOException("mega-versao");
    Arrays.fill(secret, (byte) 0);
    JSONObject ask = new JSONObject().put("a", "us").put("user", who).put("uh", Cloud.pack(proof));
    if (!code.isEmpty()) ask.put("mfa", code);
    JSONObject in = object(Cloud.ask("", ask, null));
    byte[] master = Cloud.runCipher(key, "ECB", null, Arrays.copyOf(Cloud.unpack(in.getString("k")), 16));
    if (!in.has("csid") || !in.has("privk")) throw new IOException("mega-incompleta");
    byte[] hidden = Cloud.unpack(in.getString("privk"));
    byte[] mine = Cloud.runCipher(master, "ECB", null, Arrays.copyOf(hidden, hidden.length / 16 * 16));
    int[] at = {0};
    BigInteger p = number(mine, at), q = number(mine, at), d = number(mine, at);
    at[0] = 0;
    BigInteger c = number(Cloud.unpack(in.getString("csid")), at);
    if (p.signum() == 0 || q.signum() == 0) throw new IOException("mega-9");
    byte[] plain = c.modPow(d, p.multiply(q)).toByteArray();
    int skip = plain[0] == 0 ? 1 : 0;
    ArchiveIndex.check(plain.length >= skip + 43);
    Session s = new Session(master, Cloud.pack(Arrays.copyOfRange(plain, skip, skip + 43)), who);
    // Only a session that MEGA recognizes is kept.
    object(Cloud.ask("&sid=" + s.sid, new JSONObject().put("a", "ug"), null));
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (DataOutputStream out = new DataOutputStream(bytes)) {
      out.writeByte(1);
      out.write(s.key);
      out.writeUTF(s.sid);
      out.writeUTF(s.email);
    }
    synchronized (Account.class) {
      forget();
      safe.drop(TREE);
      synchronized (door) {
        session = s;
        over = false;
        try {
          safe.write(SESSION, bytes.toByteArray());
          return true;
        } catch (Exception withoutVault) {
          safe.drop(SESSION);
          return false;
        }
      }
    }
  }

  /** Ends the session, here and at MEGA. */
  static synchronized void leave() {
    String sid = null;
    try {
      sid = sid();
    } catch (IOException none) {
      sid = null;
    }
    synchronized (door) {
      session = null;
      over = false;
      safe.drop(SESSION);
    }
    forget();
    safe.drop(TREE);
    if (sid != null)
      try {
        Cloud.ask("&sid=" + sid, new JSONObject().put("a", "sml"), null);
      } catch (Exception away) {
        return; // Here it is over all the same.
      }
  }

  private static JSONObject object(Object o) throws IOException {
    if (o instanceof JSONObject) return (JSONObject) o;
    throw new IOException("mega");
  }

  /** A number the way MEGA writes them: how many bits, and the bytes. */
  private static BigInteger number(byte[] b, int[] at) throws IOException {
    ArchiveIndex.check(at[0] + 2 <= b.length);
    int n = ((b[at[0]] & 255) << 8 | b[at[0] + 1] & 255) + 7 >> 3, from = at[0] + 2;
    ArchiveIndex.check(from + n <= b.length);
    at[0] = from + n;
    return new BigInteger(1, Arrays.copyOfRange(b, from, from + n));
  }

  /** From the password to the key: PBKDF2 with HMAC-SHA-512, a hundred thousand times. */
  static byte[] stretch(byte[] password, byte[] salt) throws Exception {
    if (sum != null)
      try {
        byte[] quick = sum.of(password, salt, TURNS);
        if (quick != null && quick.length >= 32) return Arrays.copyOf(quick, 32);
      } catch (LinkageError without) {
        sum = null; // In Java, then: it takes longer.
      }
    Mac mac = Net.mac("HmacSHA512");
    mac.init(new SecretKeySpec(password, "HmacSHA512"));
    mac.update(salt);
    mac.update(new byte[] {0, 0, 0, 1});
    byte[] u = mac.doFinal(), out = Arrays.copyOf(u, 32);
    for (int i = 1; i < TURNS; i++) {
      mac.update(u);
      mac.doFinal(u, 0);
      for (int k = 0; k < 32; k++) out[k] ^= u[k];
    }
    return out;
  }

  private static Cipher lock(byte[] key) throws Exception {
    Cipher c = Net.aes("ECB");
    c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"));
    return c;
  }

  /** The same, for the accounts from before 2018. */
  static byte[] old(byte[] password) throws Exception {
    byte[] key = {(byte) 0x93, (byte) 0xc4, 0x67, (byte) 0xe3, 0x7d, (byte) 0xb0, (byte) 0xc7, (byte) 0xa4, (byte) 0xd1, (byte) 0xbe, 0x3f, (byte) 0x81, 1, 0x52, (byte) 0xcb, 0x56};
    Cipher[] each = new Cipher[(password.length + 15) / 16];
    for (int i = 0; i < each.length; i++) each[i] = lock(Arrays.copyOfRange(password, i * 16, i * 16 + 16));
    byte[] next = new byte[16];
    for (int r = 0; r < 65536; r++)
      for (Cipher c : each) {
        c.update(key, 0, 16, next, 0);
        byte[] t = key;
        key = next;
        next = t;
      }
    return key;
  }

  /** What proves to MEGA that the password is known, in those accounts. */
  static byte[] seal(byte[] who, byte[] key) throws Exception {
    byte[] h = new byte[16], next = new byte[16];
    for (int i = 0; i < who.length; i++) h[i & 15] ^= who[i];
    Cipher c = lock(key);
    for (int i = 0; i < 16384; i++) {
      c.update(h, 0, 16, next, 0);
      byte[] t = h;
      h = next;
      next = t;
    }
    return new byte[] {h[0], h[1], h[2], h[3], h[8], h[9], h[10], h[11]};
  }

  // ---- What is in it --------------------------------------------------------------------------------

  /** A folder, a comic or a game. Everything else in the account is passed over. */
  private static final class Node {
    String up, name;
    final boolean folder;
    final long size;
    final byte[] key;

    Node(String up, String name, boolean folder, long size, byte[] key) {
      this.up = up;
      this.name = name;
      this.folder = folder;
      this.size = size;
      this.key = key;
    }
  }

  /** A folder, for him to choose. */
  static final class Folder {
    final String id, name;
    /** With the ones in the folders inside it. */
    final int comics;
    /** What it has inside, when it is the one that is open. */
    final List<Folder> inside = new ArrayList<>();

    Folder(String id, String name, int comics) {
      this.id = id;
      this.name = name;
      this.comics = comics;
    }
  }

  private static final int LATER = 4000;
  private static Map<String, Node> nodes;
  private static String root = "", point = "";
  private static long asked;
  private static boolean seen;

  /** Gives the memory back. It is asked for again when it is needed. */
  static synchronized void rest() {
    if (nodes != null && (!seen || System.nanoTime() - asked > 60000000000L)) forget();
  }

  private static synchronized void forget() {
    nodes = null;
    root = point = "";
    seen = looked = false;
  }

  /** The folders as they are now. When they were seen before, only what changed is asked for. */
  private static synchronized void look() throws Exception {
    if (nodes != null && seen && System.nanoTime() - asked < 20000000000L) return;
    Session s = session();
    if (nodes == null && !looked) {
      looked = true;
      recall();
    }
    boolean was = nodes != null;
    int[] many = {0};
    if (nodes == null || point.isEmpty() || !changes(s, many)) {
      whole(s);
      try {
        changes(s, many); // The list MEGA sends may be from a while ago: it says from when.
      } catch (IOException later) {
        many[0]++; // The list is here all the same, and the next time goes on from the same place.
      }
      was = false;
    }
    asked = System.nanoTime();
    seen = true;
    if (!was || many[0] > 0) keep();
  }

  private static void whole(Session s) throws Exception {
    Map<String, Node> all = new HashMap<>();
    List<JSONObject> later = new ArrayList<>();
    Map<String, byte[]> shares = new HashMap<>();
    String[] top = {"", ""};
    Cloud.Titles names = new Cloud.Titles(s.key);
    Cipher sign = lock(s.key);
    passed = 0;
    Cloud.ask(
        "&sid=" + s.sid,
        new JSONObject().put("a", "f").put("c", 1).put("r", 1),
        in ->
            Peel.walk(
                in,
                "f",
                new Peel.Found() {
                  public void one(JSONObject n) throws Exception {
                    passed++;
                    if (n.optInt("t", -1) == 2) top[0] = n.optString("h");
                    if (!add(all, n, names) && later.size() < LATER) later.add(n);
                  }

                  public void other(String name, Object value) throws Exception {
                    if (name.equals("sn") && value != null) top[1] = String.valueOf(value);
                    if (!name.equals("ok") || !(value instanceof JSONArray)) return;
                    // The keys of the folders he shares: what others put there is locked with them.
                    JSONArray a = (JSONArray) value;
                    for (int i = 0; i < a.length(); i++) {
                      JSONObject o = a.optJSONObject(i);
                      if (o == null || !o.optString("h").matches("[A-Za-z0-9_-]{8}")) continue;
                      byte[] proof = Cloud.unpack(o.optString("ha")), k = Cloud.unpack(o.optString("k"));
                      String h = o.getString("h");
                      if (k.length == 16 && Arrays.equals(proof, sign.doFinal((h + h).getBytes("US-ASCII")))) shares.put(h, names.key(k));
                    }
                  }
                }));
    ArchiveIndex.check(!top[0].isEmpty());
    if (!shares.isEmpty())
      for (JSONObject n : later)
        for (String part : n.optString("k").split("/")) {
          byte[] key = shares.get(part.substring(0, Math.max(0, part.indexOf(':'))));
          if (key != null && add(all, n, new Cloud.Titles(key))) break;
        }
    nodes = all;
    root = top[0];
    point = top[1];
  }

  /** False: it is one of ours, and its key did not open. */
  private static boolean add(Map<String, Node> all, JSONObject n, Cloud.Titles names) {
    int kind = n.optInt("t", -1);
    String h = n.optString("h"), up = n.optString("p");
    if (h.length() != 8 || kind != 1 && kind != 0) return true;
    long size = n.optLong("s");
    if (kind == 0 && size <= 0) return true;
    for (String part : n.optString("k").split("/"))
      try {
        byte[] wrapped = Cloud.unpack(part.substring(part.indexOf(':') + 1));
        if (wrapped.length != (kind == 1 ? 16 : 32)) continue;
        byte[] key = names.key(wrapped);
        String title = names.name(n.getString("a"), key);
        // A picture alone may be a page in the folder of a link, but in his whole MEGA it is one of his photos.
        if (kind == 1 || Cloud.valid(title) && !ArchiveIndex.image(title) || os.cloudpanels.play.Hint.kept(title, size) || os.cloudpanels.books.Kind.kept(title, size)) all.put(h, new Node(up, title, kind == 1, size, key));
        else all.remove(h);
        return true;
      } catch (Exception another) {
        continue;
      }
    return false;
  }

  /** What changed since the list was made. False: it has to be asked for again from the start. */
  private static boolean changes(Session s, int[] many) throws Exception {
    Set<String> gone = new HashSet<>();
    Cloud.Titles names = new Cloud.Titles(s.key);
    long began = System.nanoTime();
    String from = point;
    boolean all = false;
    try {
      all = follow(s, many, gone, names, began);
    } finally {
      // Half of it is no use: the next time goes over the same again, from the same place.
      if (!all) point = from;
    }
    if (all) for (String h : gone) nodes.remove(h);
    return all;
  }

  private static boolean follow(Session s, int[] many, Set<String> gone, Cloud.Titles names, long began) throws Exception {
    for (int round = 0, busy = 0; round < 200 && System.nanoTime() - began < 60000000000L; ) {
      Object r;
      try {
        r = news(s);
      } catch (IOException | JSONException | OutOfMemoryError e) {
        if (e instanceof IOException && (Net.offline(e) || String.valueOf(e.getMessage()).startsWith("http"))) throw e;
        return false; // So much changed that it does not fit here at once: the whole list, then, which comes one by one.
      }
      if (r instanceof Number) {
        int code = ((Number) r).intValue();
        if (code == -3 && busy++ < 3) {
          Thread.sleep(900L * busy);
          continue;
        }
        if (code == -15) {
          over = true;
          throw new IOException("mega-15");
        }
        return false;
      }
      JSONObject o = object(r);
      if (o.has("w")) return true;
      JSONArray a = o.optJSONArray("a");
      for (int i = 0; a != null && i < a.length(); i++) {
        JSONObject c = a.optJSONObject(i);
        if (c == null) continue;
        String what = c.optString("a"), n = c.optString("n");
        if (what.equals("d")) {
          gone.add(n);
          many[0]++;
        } else if (what.equals("u") && nodes.containsKey(n) && c.has("at"))
          try {
            nodes.get(n).name = names.name(c.getString("at"), nodes.get(n).key);
            many[0]++;
          } catch (Exception strange) {
            continue;
          }
        else if (what.equals("t") && c.optJSONObject("t") != null)
          // The second list is of the versions from before: they go under the file, and out of sight.
          for (String which : new String[] {"f", "f2"}) {
            JSONArray f = c.getJSONObject("t").optJSONArray(which);
            for (int k = 0; f != null && k < f.length(); k++) {
              JSONObject it = f.optJSONObject(k);
              if (it == null) continue;
              gone.remove(it.optString("h")); // It only went to another folder.
              add(nodes, it, names);
              many[0]++;
            }
          }
      }
      round++;
      String next = o.optString("sn");
      if (next.isEmpty() || next.equals(point)) return true;
      point = next;
    }
    return false;
  }

  private static Object news(Session s) throws Exception {
    HttpURLConnection c = Net.open(Net.MEGA + "sc?sn=" + java.net.URLEncoder.encode(point, "UTF-8") + "&ssl=1&sid=" + s.sid);
    try {
      c.setDoOutput(true);
      c.setRequestMethod("POST");
      c.setFixedLengthStreamingMode(0);
      c.getOutputStream().close();
      int status = c.getResponseCode();
      if (status != 200) throw new IOException("http" + status);
      Object o = new JSONTokener(new String(ArchiveIndex.read(c.getInputStream(), 8 * ArchiveIndex.MB), "UTF-8")).nextValue();
      return o instanceof JSONArray ? ((JSONArray) o).opt(0) : o;
    } finally {
      c.disconnect();
    }
  }

  // ---- From one day to the other -----------------------------------------------------------------------

  private static void keep() {
    try {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream(nodes.size() * 90 + 256);
      try (DataOutputStream out = new DataOutputStream(bytes)) {
        out.writeByte(5); // The first ones did not have the games, the others not all of them, the third the CB7, and the fourth the books.
        out.writeUTF(root);
        out.writeUTF(point);
        out.writeInt(nodes.size());
        for (Map.Entry<String, Node> e : nodes.entrySet()) {
          Node n = e.getValue();
          out.writeUTF(e.getKey());
          out.writeUTF(n.up);
          out.writeUTF(n.name.length() > 400 ? n.name.substring(0, 400) : n.name);
          out.writeBoolean(n.folder);
          out.writeLong(n.size);
          out.writeByte(n.key.length);
          out.write(n.key);
        }
      }
      safe.write(TREE, bytes.toByteArray());
    } catch (Exception | OutOfMemoryError e) {
      safe.drop(TREE); // It is asked for whole the next time.
    }
  }

  private static void recall() {
    try {
      byte[] b = safe.read(TREE);
      if (b == null) return;
      DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
      ArchiveIndex.check(in.readByte() == 5);
      String r = in.readUTF(), p = in.readUTF();
      Map<String, Node> all = new HashMap<>();
      for (int i = in.readInt(); i > 0; i--) {
        String h = in.readUTF(), up = in.readUTF(), name = in.readUTF();
        boolean folder = in.readBoolean();
        long size = in.readLong();
        byte[] key = new byte[in.readByte()];
        in.readFully(key);
        all.put(h, new Node(up, name, folder, size, key));
      }
      nodes = all;
      root = r;
      point = p;
    } catch (Exception | OutOfMemoryError e) {
      nodes = null;
    }
  }

  // ---- For the library ---------------------------------------------------------------------------------

  /** Every folder that this one is inside of, itself first, up to the top. Empty: it is in the bin, or lost. */
  private static List<String> above(String h) {
    List<String> up = new ArrayList<>();
    for (int i = 0; i < 40 && h != null; i++) {
      up.add(h);
      if (h.equals(root)) return up;
      Node n = nodes.get(h);
      h = n == null || !n.folder ? null : n.up;
    }
    return new ArrayList<>();
  }

  /** A folder with the ones it has inside, to choose from. Null: the top. fresh: asks MEGA what changed. */
  static synchronized Folder open(String of, boolean fresh) throws Exception {
    if (fresh) seen = false;
    look();
    String in = of == null ? root : of;
    Node at = nodes.get(in);
    if (!in.equals(root) && (at == null || !at.folder || above(in).isEmpty())) throw new IOException("mega-9");
    Map<String, int[]> many = new HashMap<>();
    Map<String, List<String>> ways = new HashMap<>();
    for (Node n : nodes.values()) {
      if (n.folder || !Cloud.valid(n.name)) continue;
      List<String> way = ways.get(n.up);
      if (way == null) ways.put(n.up, way = above(n.up));
      for (String h : way) {
        int[] c = many.get(h);
        if (c == null) many.put(h, c = new int[1]);
        c[0]++;
      }
    }
    Folder out = new Folder(in, in.equals(root) ? TOP : at.name, many.containsKey(in) ? many.get(in)[0] : 0);
    for (Map.Entry<String, Node> e : nodes.entrySet()) {
      Node n = e.getValue();
      if (!n.folder || !n.up.equals(in)) continue;
      int[] c = many.get(e.getKey());
      out.inside.add(new Folder(e.getKey(), n.name, c == null ? 0 : c[0]));
    }
    Collections.sort(out.inside, (a, b) -> ArchiveIndex.order(a.name, b.name));
    return out;
  }

  /** The comics of a folder of the account, the same way they come from a link. */
  static ArrayList<Cloud> list(String of) throws Exception {
    return list(of, (n, size) -> Cloud.valid(n));
  }

  /** What is wanted of the whole account, as it is now. */
  static synchronized ArrayList<Cloud> games(Cloud.Wanted wanted) throws Exception {
    seen = false;
    look();
    return list(root, wanted);
  }

  private static synchronized ArrayList<Cloud> list(String of, Cloud.Wanted wanted) throws Exception {
    look();
    Node top = nodes.get(of);
    if (!of.equals(root) && (top == null || !top.folder || above(of).isEmpty())) throw new IOException("mega-9");
    Map<String, String> places = new HashMap<>();
    ArrayList<Cloud> files = new ArrayList<>();
    for (Map.Entry<String, Node> e : nodes.entrySet()) {
      Node n = e.getValue();
      if (n.folder || !wanted.is(n.name, n.size)) continue;
      String place = places.get(n.up);
      if (place == null) {
        List<String> up = above(n.up);
        int last = up.indexOf(of);
        StringBuilder s = new StringBuilder();
        for (int i = last; i >= 0 && s.length() < 512; i--) s.append(" / ").append(up.get(i).equals(root) ? TOP : nodes.get(up.get(i)).name);
        places.put(n.up, place = last < 0 ? "" : "MEGA" + s);
      }
      if (!place.isEmpty()) files.add(new Cloud(MINE, e.getKey(), n.name, place, n.size, n.key));
    }
    return files;
  }
}
