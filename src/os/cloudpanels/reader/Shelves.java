package os.cloudpanels.reader;

import android.content.*;
import android.graphics.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * What is kept on the tablet about the folders opened from MEGA: each list as last seen, so a folder
 * shows at once and also without a connection, and the comic being read, so it opens straight away.
 * Lists and keys are locked in the vault. A link used only for a session leaves nothing behind.
 */
public final class Shelves {
  private static Shelves instance;
  private final Context app;
  final SharedPreferences access, reading;
  private final File folder, local, picture;
  final ExecutorService disk = Executors.newSingleThreadExecutor();
  private String written = "";

  public static synchronized Shelves of(Context c) {
    if (instance == null) instance = new Shelves(c.getApplicationContext());
    return instance;
  }

  private Shelves(Context c) {
    app = c;
    access = c.getSharedPreferences("shelves", Context.MODE_PRIVATE);
    reading = c.getSharedPreferences("independent", Context.MODE_PRIVATE);
    folder = new File(c.getFilesDir(), "estantes");
    folder.mkdirs();
    local = new File(c.getFilesDir(), "estante-local");
    picture = new File(c.getFilesDir(), "capa-leitura.jpg");
    Account.start(new Locked(), os.cloudpanels.brisa.Engine::stretch);
    Hashcash.fast = os.cloudpanels.brisa.Engine::cash;
  }

  /** What is left of having entered in MEGA: in files of this app that only this device opens. */
  private final class Locked implements Account.Safe {
    private File at(String what) {
      return new File(app.getFilesDir(), what);
    }

    public byte[] read(String what) throws Exception {
      byte[] box = Stash.read(at(what));
      return box == null ? null : Vault.unlock(app, box);
    }

    public void write(String what, byte[] data) throws Exception {
      byte[] box = Vault.lock(app, data);
      if (data.length < 4096 && !Arrays.equals(data, Vault.unlock(app, box))) throw new IOException("vault");
      if (!Stash.write(at(what), box)) throw new IOException("vault");
    }

    public void drop(String what) {
      at(what).delete();
    }
  }

  boolean saved(String key) {
    return key != null && !key.isEmpty() && access.contains("box-" + key);
  }

  ArrayList<String> keys() {
    ArrayList<String> list = new ArrayList<>();
    for (String k : access.getAll().keySet()) if (k.startsWith("box-")) list.add(k.substring(4));
    Collections.sort(
        list,
        (i, j) -> access.getString("title-" + i, "").compareToIgnoreCase(access.getString("title-" + j, "")));
    return list;
  }

  // ---- Links -------------------------------------------------------------------

  private static final String SECOND = "2:";

  /** Keeps the link of a folder. name: null leaves the one it has. Not on the main thread. */
  void hold(String key, String name, String uri) throws Exception {
    String box = Vault.lockText(app, uri.getBytes("UTF-8"));
    if (!uri.equals(new String(Vault.unlockText(app, box), "UTF-8"))) throw new IOException("vault");
    SharedPreferences.Editor e = access.edit().putString("box-" + key, SECOND + box);
    if (name != null) e.putString("title-" + key, name).putString("recent", key);
    if (!e.commit()) throw new IOException("vault");
  }

  String link(String key) throws IOException {
    String box = access.getString("box-" + key, "");
    try {
      if (box.startsWith(SECOND))
        return Cloud.known(new String(Vault.unlockText(app, box.substring(SECOND.length())), "UTF-8"));
      String uri = Cloud.normalize(Vault.open(box)); // As it was kept before.
      hold(key, null, uri);
      return uri;
    } catch (Exception e) {
      throw new IOException("vault");
    }
  }

  // ---- Lists -------------------------------------------------------------------

  /** Not on the main thread. */
  void keep(String key, List<Cloud> files) {
    if (!saved(key)) return;
    try {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream(files.size() * 110 + 64);
      DataOutputStream out = new DataOutputStream(bytes);
      out.writeByte(1);
      out.writeUTF(files.isEmpty() || files.get(0).share == null ? "" : files.get(0).share);
      Map<String, Integer> dirs = new LinkedHashMap<>();
      for (Cloud f : files) if (!dirs.containsKey(f.dir)) dirs.put(f.dir, dirs.size());
      out.writeInt(dirs.size());
      for (String d : dirs.keySet()) out.writeUTF(d);
      out.writeInt(files.size());
      for (Cloud f : files) {
        out.writeUTF(f.node);
        out.writeUTF(f.name);
        out.writeInt(dirs.get(f.dir));
        out.writeLong(f.size());
        out.writeByte(f.secret.length);
        out.write(f.secret);
      }
      out.flush();
      Stash.write(new File(folder, key), Vault.lock(app, bytes.toByteArray()));
    } catch (Exception e) {
      new File(folder, key).delete();
    }
  }

  /** The list as last seen, or null. Not on the main thread. */
  ArrayList<Cloud> kept(String key) {
    byte[] box = Stash.read(new File(folder, key));
    if (box == null || !saved(key)) return null;
    try {
      DataInputStream in = new DataInputStream(new ByteArrayInputStream(Vault.unlock(app, box)));
      ArchiveIndex.check(in.readByte() == 1);
      String share = in.readUTF();
      String[] dirs = new String[in.readInt()];
      for (int i = 0; i < dirs.length; i++) dirs[i] = in.readUTF();
      int n = in.readInt();
      ArrayList<Cloud> files = new ArrayList<>(n);
      for (int i = 0; i < n; i++) {
        String node = in.readUTF(), name = in.readUTF(), dir = dirs[in.readInt()];
        long size = in.readLong();
        byte[] secret = new byte[in.readByte()];
        in.readFully(secret);
        files.add(new Cloud(share.isEmpty() ? null : share, node, name, dir, size, secret));
      }
      return files.isEmpty() ? null : files;
    } catch (Exception e) {
      return null;
    }
  }

  long when(String key) {
    return new File(folder, key).lastModified();
  }

  /** MEGA was asked, and the list is the same as the one kept. */
  void seen(String key) {
    if (!key.isEmpty()) access.edit().putLong("visto-" + key, System.currentTimeMillis()).commit();
  }

  /** The last time the list was as in MEGA. */
  long fresh(String key) {
    return Math.max(when(key), access.getLong("visto-" + key, 0));
  }

  void forget(String key) {
    new File(folder, key).delete();
    if (key.equals(access.getString("ultimaPasta", ""))) forgetLast();
  }

  /** The comics found in the tablet's folders the last time they were looked through. */
  void keepLocal(Collection<Book> books) {
    try {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      DataOutputStream out = new DataOutputStream(bytes);
      List<Book> plain = new ArrayList<>();
      for (Book b : books) if (b.local != null && b.folder.startsWith("/")) plain.add(b);
      out.writeInt(plain.size());
      for (Book b : plain) {
        out.writeUTF(b.local.getPath());
        out.writeLong(b.size());
      }
      Stash.write(local, bytes.toByteArray());
    } catch (IOException ignored) {
    }
  }

  Map<String, Long> keptLocal() {
    Map<String, Long> out = new LinkedHashMap<>();
    byte[] b = Stash.read(local);
    if (b == null) return out;
    try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(b))) {
      for (int n = in.readInt(); n > 0; n--) out.put(in.readUTF(), in.readLong());
    } catch (IOException ignored) {
    }
    return out;
  }

  // ---- The comic being read ------------------------------------------------------

  /** Page (from zero) of the comic open now: what "Ler" goes back to. */
  void remember(Book b, int page, int total) {
    if (b.remote != null && !saved(b.shelf)) {
      forgetLast(); // Opened with a link for this session only.
      return;
    }
    String title = b.title;
    if (title.contains("/") || title.contains("\\") || title.contains("mega.nz")) title = "HQ";
    reading
        .edit()
        .putString("ultimaId", b.id)
        .putString("ultimaTitulo", title.substring(0, Math.min(128, title.length())))
        .putInt("ultimaPagina", page + 1)
        .putInt("ultimaTotal", total)
        .putString("ultimaFonte", b.remote == null ? "local" : "mega")
        .remove("ultimaLonge")
        .apply();
    if (written.equals(b.id)) return;
    written = b.id;
    access.edit().putString("ultimaPasta", b.shelf).apply();
    disk.execute(() -> seal(b));
  }

  private void seal(Book b) {
    String box = "";
    try {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      DataOutputStream out = new DataOutputStream(bytes);
      out.writeUTF(b.id);
      if (b.sample) out.writeByte(4);
      else if (b.remote != null) {
        out.writeByte(1);
        out.writeUTF(b.shelf);
        out.writeUTF(b.remote.share == null ? "" : b.remote.share);
        out.writeUTF(b.remote.node);
        out.writeUTF(b.remote.name);
        out.writeUTF(b.remote.dir);
        out.writeLong(b.remote.size());
        out.writeByte(b.remote.secret.length);
        out.write(b.remote.secret);
      } else {
        out.writeByte(b.node == null ? 2 : 3);
        out.writeUTF(b.local.getPath());
        if (b.node != null) {
          out.writeUTF(b.node);
          out.writeUTF(b.folder);
          out.writeUTF(b.title + "." + b.ext);
        }
      }
      box = Vault.lockText(app, bytes.toByteArray());
    } catch (Exception withoutVault) {
      box = "";
    }
    access.edit().putString("ultimaCaixa", box).apply();
  }

  /** Not on the main thread. Null when there is none, or it can not be opened on its own. */
  Book last() {
    String box = access.getString("ultimaCaixa", ""), id = reading.getString("ultimaId", "");
    if (box.isEmpty() || id.isEmpty()) return null;
    try {
      DataInputStream in = new DataInputStream(new ByteArrayInputStream(Vault.unlockText(app, box)));
      if (!in.readUTF().equals(id)) return null;
      int kind = in.readByte();
      Book b;
      if (kind == 1) {
        String shelf = in.readUTF(), share = in.readUTF(), node = in.readUTF(), name = in.readUTF(), dir = in.readUTF();
        long size = in.readLong();
        byte[] secret = new byte[in.readByte()];
        in.readFully(secret);
        if (!saved(shelf)) return null;
        b = new Book(null, new Cloud(share.isEmpty() ? null : share, node, name, dir, size, secret), false);
        b.shelf = shelf;
      } else if (kind == 2) b = new Book(new File(in.readUTF()), null, false);
      else if (kind == 3) b = new Book(new File(in.readUTF()), in.readUTF(), in.readUTF(), in.readUTF());
      else return null;
      return b.id.equals(id) ? b : null;
    } catch (Exception e) {
      return null;
    }
  }

  void done(String id) {
    if (id.equals(reading.getString("ultimaId", ""))) forgetLast();
  }

  void forgetLast() {
    written = "";
    if (reading.getString("ultimaId", "").isEmpty()) return;
    reading
        .edit()
        .remove("ultimaId")
        .remove("ultimaTitulo")
        .remove("ultimaPagina")
        .remove("ultimaTotal")
        .remove("ultimaFonte")
        .apply();
    access.edit().remove("ultimaPasta").remove("ultimaCaixa").apply();
  }

  /** Something newer was read on another device: "Ler" goes to it. */
  void follow(Book b, Places.Place at) {
    remember(b, at.page, at.total);
    reading.edit().putBoolean("ultimaLonge", true).apply();
  }

  // ---- For the first screen --------------------------------------------------------

  /** The page the reading stopped at, for the big button. The bitmap is still being shown. */
  void picture(Bitmap page) {
    final String id = reading.getString("ultimaId", "");
    if (id.isEmpty()) return;
    disk.execute(
        () -> {
          try {
            float s = Math.min(1, 640f / page.getWidth());
            int w = Math.round(page.getWidth() * s), h = Math.round(page.getHeight() * s);
            Bitmap small = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
            Canvas c = new Canvas(small);
            c.drawColor(Color.WHITE);
            c.drawBitmap(page, null, new RectF(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            small.compress(Bitmap.CompressFormat.JPEG, 82, out);
            small.recycle();
            if (Stash.write(picture, out.toByteArray())) reading.edit().putString("ultimaCapa", id).apply();
          } catch (Throwable ignored) {
          }
        });
  }

  /** A file with a picture of the comic "Ler" goes back to, or null. */
  public File picture() {
    String id = reading.getString("ultimaId", "");
    if (id.isEmpty()) return null;
    if (id.equals(reading.getString("ultimaCapa", "")) && picture.isFile()) return picture;
    File cover = new File(new File(app.getFilesDir(), "capas"), id);
    return cover.length() > 100 ? cover : null;
  }

  /** The cover of that same comic, or the page where it stopped while there is no cover yet. */
  public File cover() {
    String id = reading.getString("ultimaId", "");
    if (id.isEmpty()) return null;
    File cover = new File(new File(app.getFilesDir(), "capas"), id);
    return cover.length() > 100 ? cover : picture();
  }

  /** Gets the vault open ahead of time: the first use is slow. */
  public void warm() {
    disk.execute(
        () -> {
          Vault.heal(app);
          Account.email();
          last();
        });
  }
}
