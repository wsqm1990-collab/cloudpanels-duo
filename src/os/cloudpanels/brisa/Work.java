package os.cloudpanels.brisa;

import android.app.ActivityManager;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/**
 * A drawing: its layers, what was done to them, and how it is kept in a file. The file is the same
 * one of always (CPS/1): what is new goes in fields the older versions do not look at.
 */
final class Work {
  static final String EXT = ".cpstudio";
  static final int M = 1024 * 1024;
  static final String[] MODES = {
    T.s("Normal"), T.s("Multiply"), T.s("Darken"), T.s("Color burn"), T.s("Linear burn"), T.s("Darker color"), T.s("Lighten"), T.s("Screen"), T.s("Color dodge"), T.s("Add"),
    T.s("Lighter color"), T.s("Overlay"), T.s("Soft light"), T.s("Hard light"), T.s("Vivid light"), T.s("Linear light"), T.s("Pin light"), T.s("Hard mix"), T.s("Difference"), T.s("Exclusion"),
    T.s("Subtract"), T.s("Divide"), T.s("Hue"), T.s("Saturation"), T.s("Color"), T.s("Luminosity")
  };
  static final String[] SIGNS = {T.s("N"), T.s("M"), T.s("Dk"), T.s("CB"), T.s("LB"), T.s("DC"), T.s("Lt"), T.s("S"), T.s("CD"), T.s("Ad"), T.s("LC"), T.s("O"), T.s("SL"), T.s("HL"), T.s("VL"), T.s("LL"), T.s("PL"), T.s("HM"), T.s("Df"), T.s("Ex"), T.s("Sb"), T.s("Dv"), T.s("Hu"), T.s("Sa"), T.s("C"), T.s("Lm")};
  /** In the order a person looks for them, by families. */
  static final int[] ORDER = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25};

  final class Layer {
    int id, mask, opacity = 255, mode;
    String name = "", key, maskKey;
    boolean on = true, clip, lock, closed;
    /** 0: by itself. */
    int group;
    /** How many times its picture stays, when it moves. */
    int stay = 1;
    /** What was written in it, as long as nobody painted over. */
    JSONObject text;
    Bitmap thumb;
    int seen = -1, version;

    Layer(int id, String name) {
      this.id = id;
      this.name = name;
      mark();
    }

    void mark() {
      key = UUID.randomUUID() + ".png";
      text = null;
      version++;
    }

    void markMask() {
      maskKey = UUID.randomUUID() + ".png";
      version++;
    }

    /** What a brush changes now: the layer, or its mask. */
    int target() {
      return masking && mask != 0 ? mask : id;
    }
  }

  final int budget;
  long doc;
  int w, h;
  File file;
  String title = "";
  boolean paper = true;
  int color = Color.WHITE;
  List<Layer> layers = new ArrayList<>();
  /** The layer in use, and whether it is its mask that is being painted. */
  int at;
  boolean masking;
  /** The one the paint bucket and the automatic selection look at. Null: all that is seen. */
  Layer reference;
  /** Groups by their number: name, and whether it is open. */
  final TreeMap<Integer, String> groups = new TreeMap<>();
  final Set<Integer> shut = new HashSet<>(), dark = new HashSet<>();
  /** Guides, and whatever else belongs to the drawing. */
  JSONObject extra = new JSONObject();
  final Frames frames = new Frames(this);
  int version, saved = -1;
  final int[] box = new int[4];

  Work(Context c, int w, int h, String title) {
    ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
    ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
    budget = room(m.totalMem);
    this.w = w;
    this.h = h;
    this.title = title;
    doc = Engine.open(w, h);
    if (doc == 0) throw new OutOfMemoryError();
  }

  /** How many megabytes the layers may take, on a tablet with this much memory. */
  private static int room(long total) {
    return (int) Math.max(96, Math.min(700, total / M * 23 / 100));
  }

  /** How many layers fit on a sheet of this size. */
  static int most(Context c, int w, int h) {
    ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
    ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
    return most(room(m.totalMem), w, h);
  }

  private static int most(int budget, int w, int h) {
    float one = w * (float) h * 4 / M;
    return (int) Math.max(3, Math.min(40, (budget - one * 3.4f) / one));
  }

  int most() {
    return most(budget, w, h);
  }

  /** Layers and masks in use, those that may still come back by undoing included. */
  int used() {
    Set<Integer> ids = new HashSet<>();
    for (Layer l : layers) {
      ids.add(l.id);
      if (l.mask != 0) ids.add(l.mask);
    }
    return ids.size();
  }

  /** Points of this sheet for each one of a sheet 1200 wide. */
  float scale() {
    return (float) Math.sqrt(w * (double) h) / 1500f;
  }

  Layer now() {
    return layers.get(Math.max(0, Math.min(at, layers.size() - 1)));
  }

  void close() {
    if (doc != 0) Engine.close(doc);
    doc = 0;
  }

  // ---- What is on the screen --------------------------------------------------------------

  /** Tells the engine the layers as they are, bottom to top. */
  void show() {
    show(frames.on ? frames.parts(frames.now(), true) : null);
  }

  /** part: how much of each layer is seen now, 0 to 100. Null: all. */
  void show(int[] part) {
    int[] v = new int[layers.size() * 5];
    int n = 0;
    for (int i = 0; i < layers.size(); i++) {
      Layer l = layers.get(i);
      int k = part == null ? 100 : part[i];
      v[n++] = l.id;
      v[n++] = l.opacity * k / 100;
      v[n++] = l.mode;
      v[n++] = (l.on && !dark.contains(l.group) && k > 0 ? Engine.ON : 0) | (l.clip && i > 0 ? Engine.CLIP : 0) | (l.lock ? Engine.LOCK : 0);
      v[n++] = l.mask;
    }
    Engine.show(doc, v, layers.size(), paper ? color | 0xff000000 : 0);
  }

  void refresh() {
    show();
    Engine.compose(doc, 0, 0, w, h);
  }

  // ---- Undoing -------------------------------------------------------------------------------

  /** Something done: doing it again undoes it. It leaves the changed box in box. */
  private abstract class Step {
    abstract void swap();

    abstract int cost();

    void drop() {}

    boolean holds(int id) {
      return false;
    }
  }

  private final class Patch extends Step {
    final int patch;
    final Layer l;
    final boolean mask;
    private JSONObject text;

    Patch(int patch, Layer l, boolean mask, JSONObject text) {
      this.patch = patch;
      this.l = l;
      this.mask = mask;
      this.text = text;
    }

    void swap() {
      Engine.patchSwap(doc, patch, box);
      if (mask) l.markMask();
      else {
        JSONObject was = l.text;
        l.mark();
        l.text = text;
        text = was;
      }
      int i = layers.indexOf(l);
      if (i >= 0) at = i;
    }

    int cost() {
      return Engine.patchBytes(doc, patch);
    }

    void drop() {
      Engine.patchFree(doc, patch);
    }

    boolean holds(int id) {
      return l.id == id || l.mask == id;
    }
  }

  /** The layers as they were, one by one. */
  private final class Order extends Step {
    private List<Object[]> all = new ArrayList<>();
    private int at;
    private boolean paper, masking;
    private int color;
    private TreeMap<Integer, String> names;
    private Set<Integer> dim;
    private Layer ref;

    Order() {
      take();
    }

    private void take() {
      at = Work.this.at;
      paper = Work.this.paper;
      masking = Work.this.masking;
      color = Work.this.color;
      names = new TreeMap<>(groups);
      dim = new HashSet<>(dark);
      ref = reference;
      all = new ArrayList<>();
      for (Layer l : layers) all.add(new Object[] {l, l.id, l.mask, l.opacity, l.mode, l.name, l.on, l.clip, l.lock, l.closed, l.group, l.key, l.maskKey, l.stay, l.text});
    }

    void swap() {
      Order now = new Order();
      List<Layer> back = new ArrayList<>();
      for (Object[] o : all) {
        Layer l = (Layer) o[0];
        l.id = (int) o[1];
        l.mask = (int) o[2];
        l.opacity = (int) o[3];
        l.mode = (int) o[4];
        l.name = (String) o[5];
        l.on = (boolean) o[6];
        l.clip = (boolean) o[7];
        l.lock = (boolean) o[8];
        l.closed = (boolean) o[9];
        l.group = (int) o[10];
        l.key = (String) o[11];
        l.maskKey = (String) o[12];
        l.stay = (int) o[13];
        l.text = (JSONObject) o[14];
        l.version++;
        back.add(l);
      }
      layers = back;
      Work.this.at = at;
      Work.this.paper = paper;
      Work.this.masking = masking;
      Work.this.color = color;
      groups.clear();
      groups.putAll(names);
      dark.clear();
      dark.addAll(dim);
      reference = ref;
      all = now.all;
      at = now.at;
      paper = now.paper;
      masking = now.masking;
      color = now.color;
      names = now.names;
      dim = now.dim;
      ref = now.ref;
      box[0] = box[1] = 0;
      box[2] = w;
      box[3] = h;
    }

    int cost() {
      return 2048;
    }

    boolean holds(int id) {
      for (Object[] o : all) if ((int) o[1] == id || (int) o[2] == id) return true;
      return false;
    }
  }

  /** Several at once. */
  private final class Many extends Step {
    final List<Step> all;

    Many(List<Step> all) {
      this.all = all;
    }

    void swap() {
      int l = w, t = h, r = 0, b = 0;
      Collections.reverse(all);
      for (Step s : all) {
        s.swap();
        if (box[2] <= box[0]) continue;
        l = Math.min(l, box[0]);
        t = Math.min(t, box[1]);
        r = Math.max(r, box[2]);
        b = Math.max(b, box[3]);
      }
      box[0] = Math.min(l, r);
      box[1] = Math.min(t, b);
      box[2] = r;
      box[3] = b;
    }

    int cost() {
      int n = 0;
      for (Step s : all) n += s.cost();
      return n;
    }

    void drop() {
      for (Step s : all) s.drop();
    }

    boolean holds(int id) {
      for (Step s : all) if (s.holds(id)) return true;
      return false;
    }
  }

  /** The whole sheet turned over: once more, and it is back. */
  private final class Flip extends Step {
    final boolean across;

    Flip(boolean across) {
      this.across = across;
    }

    void swap() {
      Set<Integer> ids = new HashSet<>();
      for (Layer l : layers) {
        if (ids.add(l.id)) Engine.flip(doc, l.id, across);
        if (l.mask != 0 && ids.add(l.mask)) Engine.flip(doc, l.mask, across);
        l.mark(); // Words read backwards are only a drawing.
        if (l.mask != 0) l.markMask();
      }
      box[0] = box[1] = 0;
      box[2] = w;
      box[3] = h;
    }

    int cost() {
      return 64;
    }
  }

  void flip(boolean across) {
    Flip f = new Flip(across);
    f.swap();
    record(f);
  }

  /** The sheet has another size now: nothing of before can be undone. */
  void resized(int w, int h) {
    this.w = w;
    this.h = h;
    for (Layer l : layers) {
      l.mark();
      if (l.mask != 0) l.markMask();
      l.thumb = null;
    }
    version++;
  }

  private final LinkedList<Step> back = new LinkedList<>(), forward = new LinkedList<>();
  private List<Step> open;

  boolean undoes() {
    return !back.isEmpty();
  }

  boolean redoes() {
    return !forward.isEmpty();
  }

  /** What comes next, until end(), counts as a single thing. */
  void begin() {
    if (open == null) open = new ArrayList<>();
  }

  void end() {
    List<Step> all = open;
    open = null;
    if (all == null || all.isEmpty()) return;
    record(all.size() == 1 ? all.get(0) : new Many(all));
  }

  private void record(Step s) {
    version++;
    if (open != null) {
      open.add(s);
      return;
    }
    for (Step f : forward) f.drop();
    forward.clear();
    back.addLast(s);
    int cost = 0, room = Math.max(24, budget / 4) * M;
    for (Step x : back) cost += x.cost();
    while (back.size() > 1 && (cost > room || back.size() > 120)) {
      Step x = back.removeFirst();
      cost -= x.cost();
      x.drop();
    }
    sweep();
  }

  /** The layers that nobody can bring back any more leave the memory. */
  private void sweep() {
    for (int id = 1; id <= Engine.MOST; id++) {
      if (!alive.contains(id)) continue;
      boolean held = false;
      for (Layer l : layers) held |= l.id == id || l.mask == id;
      if (!held) for (Step s : back) held |= s.holds(id);
      if (!held) for (Step s : forward) held |= s.holds(id);
      if (!held && open != null) for (Step s : open) held |= s.holds(id);
      if (held) continue;
      Engine.layerFree(doc, id);
      alive.remove(id);
    }
  }

  private final Set<Integer> alive = new HashSet<>();

  /** Nothing before this can be undone. */
  void forget() {
    for (Step s : back) s.drop();
    for (Step s : forward) s.drop();
    back.clear();
    forward.clear();
    open = null;
    sweep();
  }

  /** A new layer in memory. When there is no room, what could be undone longest ago goes first. */
  private int room(int from) {
    for (; ; ) {
      int id = alive.size() >= Math.min(Engine.MOST, most() + 6) ? 0 : from == 0 ? Engine.layerNew(doc) : Engine.layerCopy(doc, from);
      if (id != 0) {
        alive.add(id);
        return id;
      }
      if (!forward.isEmpty()) {
        for (Step s : forward) s.drop();
        forward.clear();
      } else if (!back.isEmpty()) back.removeFirst().drop();
      else throw new OutOfMemoryError();
      sweep();
    }
  }

  /** Undoes or does again. False: there is nothing. */
  boolean step(boolean undo) {
    LinkedList<Step> from = undo ? back : forward, to = undo ? forward : back;
    if (from.isEmpty()) return false;
    Step s = from.removeLast();
    s.swap();
    to.addLast(s);
    version++;
    if (layers.size() > 0) at = Math.max(0, Math.min(at, layers.size() - 1));
    if (now().mask == 0) masking = false;
    if (frames.on) {
      box[0] = box[1] = 0; // Another picture may be the one in use now.
      box[2] = w;
      box[3] = h;
    }
    show();
    Engine.compose(doc, box[0], box[1], box[2], box[3]);
    return true;
  }

  /** The engine finished changing the target of l: its patch is kept. False: nothing changed. */
  boolean patched(Layer l, boolean mask) {
    int p = Engine.patchEnd(doc);
    if (p == 0) return false;
    JSONObject text = l.text;
    if (mask) l.markMask();
    else l.mark();
    record(new Patch(p, l, mask, text));
    return true;
  }

  boolean patched() {
    Layer l = now();
    return patched(l, l.target() == l.mask);
  }

  // ---- Layers ------------------------------------------------------------------------------------

  /** Before anything about the layers changes. */
  void order() {
    record(new Order());
  }

  boolean full() {
    return used() >= most();
  }

  String fresh() {
    int n = 0;
    for (Layer l : layers) if (l.name.matches("(?:Layer|Camada|Capa|Calque|Livello|Ebene) [0-9]{1,6}")) n = Math.max(n, Integer.parseInt(l.name.substring(l.name.lastIndexOf(' ') + 1)));
    return T.s("Layer {0}", n + 1);
  }

  /** The first one of a new drawing. */
  Layer first(String name) {
    Layer l = new Layer(room(0), name);
    layers.add(l);
    at = layers.size() - 1;
    return l;
  }

  /** While a drawing is being put together from another file: an empty layer, and one that goes away. */
  int room() {
    return room(0);
  }

  void drop(Layer l) {
    layers.remove(l);
    at = Math.max(0, Math.min(at, layers.size() - 1));
    sweep();
  }

  Layer add(String name) {
    order();
    Layer up = now(), l = new Layer(room(0), name);
    l.group = up.group;
    layers.add(++at, l);
    masking = false;
    return l;
  }

  Layer copy(Layer from) {
    order();
    Layer l = new Layer(room(from.id), from.name.matches(".* (?:copy|cópia|copia|copie|Kopie)") ? from.name : T.s("{0} copy", from.name));
    if (from.mask != 0) {
      l.mask = room(from.mask);
      l.markMask();
    }
    l.opacity = from.opacity;
    l.mode = from.mode;
    l.on = from.on;
    l.clip = from.clip;
    l.lock = from.lock;
    l.group = from.group;
    l.stay = from.stay;
    l.text = from.text;
    layers.add(layers.indexOf(from) + 1, l);
    at = layers.indexOf(l);
    masking = false;
    return l;
  }

  void remove(Layer l) {
    if (layers.size() < 2) return;
    order();
    int i = layers.indexOf(l);
    layers.remove(l);
    if (reference == l) reference = null;
    if (at >= i) at = Math.max(0, at - 1);
    masking = false;
    tidy();
    sweep();
  }

  /** To another place, and maybe another group. */
  void move(Layer l, int to, int group) {
    order();
    Layer on = now();
    layers.remove(l);
    layers.add(Math.max(0, Math.min(to, layers.size())), l);
    l.group = group;
    at = layers.indexOf(on);
    tidy();
  }

  /** Groups without layers are no groups. */
  private void tidy() {
    Set<Integer> live = new HashSet<>();
    for (Layer l : layers) live.add(l.group);
    groups.keySet().retainAll(live);
    dark.retainAll(live);
    shut.retainAll(live);
  }

  /** Puts them together, where the highest of them is. */
  int group(List<Layer> some) {
    order();
    int g = 1;
    while (groups.containsKey(g)) g++;
    groups.put(g, T.s("Group {0}", g));
    List<Layer> in = new ArrayList<>();
    int top = 0;
    Layer on = now();
    for (Layer l : layers) if (some.contains(l)) {
      in.add(l);
      top = layers.indexOf(l);
    }
    Layer above = top + 1 < layers.size() ? layers.get(top + 1) : null;
    layers.removeAll(in);
    int to = above == null ? layers.size() : layers.indexOf(above);
    layers.addAll(to, in);
    for (Layer l : in) l.group = g;
    at = layers.indexOf(on);
    tidy();
    return g;
  }

  void ungroup(int g) {
    order();
    for (Layer l : layers) if (l.group == g) l.group = 0;
    tidy();
  }

  void mask(Layer l) {
    if (l.mask != 0) return;
    order();
    l.mask = room(0);
    if (Engine.chosen(doc)) {
      // What is chosen shows, the rest hides.
      Engine.selInvert(doc);
      Engine.fillAll(doc, l.mask, Color.BLACK, false, box);
      Engine.patchFree(doc, Engine.patchEnd(doc));
      Engine.selInvert(doc);
    }
    l.markMask();
    at = layers.indexOf(l);
    masking = true;
  }

  void unmask(Layer l) {
    if (l.mask == 0) return;
    order();
    l.mask = 0;
    l.maskKey = null;
    masking = false;
    l.version++;
    sweep();
  }

  /** Melts layers from..to (in their order) into the lowest of them. */
  void merge(int from, int to) {
    from = Math.max(0, from);
    if (to <= from) return;
    begin();
    order();
    Layer low = layers.get(from);
    show();
    int id = room(0);
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    // The lowest one keeps its own blend with what is under it; inside, it counts whole.
    int mode = low.mode, alpha = low.opacity;
    boolean clip = low.clip, on = low.on;
    low.mode = 0;
    low.opacity = 255;
    low.clip = false;
    low.on = true;
    show();
    Engine.some(doc, from, to + 1, 0, b);
    Engine.put(doc, id, b, 0, 0);
    b.recycle();
    Layer l = new Layer(id, low.name);
    l.mode = mode;
    l.opacity = alpha;
    l.clip = clip;
    l.on = on;
    l.group = low.group;
    low.mode = mode;
    low.opacity = alpha;
    low.clip = clip;
    low.on = on;
    for (int i = to; i >= from; i--) layers.remove(i);
    layers.add(from, l);
    at = from;
    masking = false;
    if (!layers.contains(reference)) reference = null;
    tidy();
    end();
    sweep();
  }

  // ---- Files ---------------------------------------------------------------------------------------

  static void ok(boolean x) throws IOException {
    if (!x) throw new IOException(T.s("Invalid or very large file"));
  }

  static boolean size(int w, int h) {
    return w >= 48 && h >= 48 && w <= 4096 && h <= 4096 && (long) w * h <= 9L * M;
  }

  static void copy(InputStream in, OutputStream out, long most) throws IOException {
    byte[] b = new byte[32768];
    int n;
    while ((n = in.read(b)) != -1) {
      most -= n;
      ok(most >= 0);
      out.write(b, 0, n);
    }
  }

  static JSONObject about(ZipFile z) throws Exception {
    ZipEntry e = z.getEntry("project.json");
    ok(e != null);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try (InputStream in = z.getInputStream(e)) {
      copy(in, out, 512 * 1024);
    }
    JSONObject o = new JSONObject(out.toString("UTF-8"));
    ok("CPS/1".equals(o.optString("format")) && o.getString("name").length() <= 80 && size(o.getInt("w"), o.getInt("h")));
    return o;
  }

  private static Bitmap decode(ZipFile z, String name, int w, int h) throws IOException {
    ZipEntry e = z.getEntry(name);
    ok(e != null && e.getSize() > 0 && e.getSize() <= 48L * M);
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    try (InputStream in = z.getInputStream(e)) {
      BitmapFactory.decodeStream(in, null, o);
    }
    ok(o.outWidth == w && o.outHeight == h);
    o.inJustDecodeBounds = false;
    o.inPreferredConfig = Bitmap.Config.ARGB_8888;
    try (InputStream in = z.getInputStream(e)) {
      Bitmap b = BitmapFactory.decodeStream(in, null, o);
      ok(b != null);
      return b;
    }
  }

  /** A picture of it, for the gallery. */
  static Bitmap look(File f, int side) throws Exception {
    try (ZipFile z = new ZipFile(f)) {
      ZipEntry e = z.getEntry("grande.jpg");
      if (e == null || side <= 224) e = z.getEntry("preview.png");
      ok(e != null && e.getSize() < 4L * M);
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      try (InputStream in = z.getInputStream(e)) {
        BitmapFactory.decodeStream(in, null, o);
      }
      ok(o.outWidth > 0 && o.outWidth <= 2048 && o.outHeight <= 2048);
      o.inJustDecodeBounds = false;
      o.inSampleSize = 1;
      while (Math.max(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= side) o.inSampleSize *= 2;
      try (InputStream in = z.getInputStream(e)) {
        return BitmapFactory.decodeStream(in, null, o);
      }
    }
  }

  /** What is already in the file under this name does not need to be written again. */
  private final Set<String> cached = new HashSet<>();

  /** duplicate: another drawing like it, with a file of its own later on. */
  static Work read(Context c, File f, boolean duplicate) throws Exception {
    try (ZipFile z = new ZipFile(f)) {
      JSONObject o = about(z);
      Work d = new Work(c, o.getInt("w"), o.getInt("h"), o.getString("name"));
      boolean done = false;
      try {
        d.paper = o.getBoolean("paper");
        d.color = o.optInt("color", Color.WHITE);
        d.extra = o.optJSONObject("extra") == null ? new JSONObject() : o.optJSONObject("extra");
        JSONObject g = o.optJSONObject("groups");
        for (Iterator<String> i = g == null ? Collections.<String>emptyList().iterator() : g.keys(); i.hasNext(); ) {
          String k = i.next();
          d.groups.put(Integer.parseInt(k), g.getJSONObject(k).optString("name", T.s("Group~2")));
          if (g.getJSONObject(k).optBoolean("off")) d.dark.add(Integer.parseInt(k));
          if (g.getJSONObject(k).optBoolean("shut")) d.shut.add(Integer.parseInt(k));
        }
        JSONArray rows = o.getJSONArray("layers");
        ok(rows.length() > 0 && rows.length() <= Engine.MOST - 6);
        for (int i = 0; i < rows.length(); i++) {
          JSONObject r = rows.getJSONObject(i);
          Layer l = d.new Layer(d.room(0), r.getString("name"));
          l.key = d.bring(z, r.getString("png"), l.id);
          l.on = r.getBoolean("on");
          l.opacity = Math.max(0, Math.min(255, r.getInt("opacity")));
          l.mode = Math.max(0, Math.min(MODES.length - 1, r.optInt("mode")));
          l.clip = r.optBoolean("clip");
          l.lock = r.optBoolean("alpha");
          l.closed = r.optBoolean("locked");
          l.group = d.groups.containsKey(r.optInt("group")) ? r.optInt("group") : 0;
          l.stay = Math.max(1, Math.min(60, r.optInt("stay", 1)));
          l.text = r.optJSONObject("text");
          if (r.has("mask")) {
            l.mask = d.room(0);
            l.maskKey = d.bring(z, r.getString("mask"), l.mask);
          }
          d.layers.add(l);
          if (r.optBoolean("reference")) d.reference = l;
        }
        d.at = Math.max(0, Math.min(rows.length() - 1, o.getInt("active")));
        d.frames.read(d.extra);
        if (duplicate) d.cached.clear();
        else {
          d.file = f;
          d.saved = 0;
        }
        done = true;
        return d;
      } finally {
        if (!done) d.close();
      }
    }
  }

  private String bring(ZipFile z, String key, int id) throws Exception {
    ok(key.matches("[0-9a-f-]{36}[.]png") && !cached.contains(key));
    Bitmap b = decode(z, key, w, h);
    if (b.getConfig() != Bitmap.Config.ARGB_8888) {
      Bitmap q = b.copy(Bitmap.Config.ARGB_8888, false);
      b.recycle();
      b = q;
    }
    Engine.put(doc, id, b, 0, 0);
    b.recycle();
    cached.add(key);
    return key;
  }

  /** The fox that comes with the app, in layers. */
  static Work demo(Context c, File folder) throws Exception {
    Work d = new Work(c, 768, 768, T.s("Brisa"));
    String[] names = {T.s("Scenery"), T.s("Colors"), T.s("My strokes"), T.s("Ink")};
    int[] from = {0, 1, -1, 2};
    for (int i = 0; i < 4; i++) {
      Layer l = d.first(names[i]);
      if (from[i] < 0) continue;
      try (InputStream in = c.getAssets().open("brisa" + from[i] + ".png")) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap b = BitmapFactory.decodeStream(in, null, o);
        ok(b != null && b.getConfig() == Bitmap.Config.ARGB_8888);
        Engine.put(d.doc, l.id, b, 0, 0);
        b.recycle();
      }
    }
    d.at = 2;
    d.file = fresh(folder);
    return d;
  }

  static File fresh(File folder) {
    return new File(folder, UUID.randomUUID() + EXT);
  }

  /** A picture from elsewhere, no larger than this. */
  static Bitmap picture(Context c, Uri uri, int side) throws Exception {
    ContentResolver r = c.getContentResolver();
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    try (InputStream s = r.openInputStream(uri)) {
      BitmapFactory.decodeStream(s, null, o);
    }
    ok(o.outWidth > 0 && o.outHeight > 0 && o.outWidth <= 20000 && o.outHeight <= 20000);
    o.inJustDecodeBounds = false;
    o.inSampleSize = 1;
    o.inPreferredConfig = Bitmap.Config.ARGB_8888;
    while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > side * 1.4f) o.inSampleSize *= 2;
    Bitmap b;
    try (InputStream s = r.openInputStream(uri)) {
      b = BitmapFactory.decodeStream(s, null, o);
    }
    ok(b != null);
    int turn = Turned.of(r, uri);
    float k = Math.min(1, side / (float) Math.max(b.getWidth(), b.getHeight()));
    if (k < 1 || turn != 0 || b.getConfig() != Bitmap.Config.ARGB_8888) {
      Matrix m = new Matrix();
      m.setScale(k, k);
      m.postRotate(turn);
      Bitmap q = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
      if (q.getConfig() != Bitmap.Config.ARGB_8888) q = q.copy(Bitmap.Config.ARGB_8888, false);
      if (q != b) b.recycle();
      b = q;
    }
    return b;
  }

  /** Copies what changed at once, and writes it down apart; then the file changes in a single move. */
  final class Save {
    private final String meta;
    final int ver = version;
    private final Bitmap small, large;
    private final Map<String, Long> images = new LinkedHashMap<>();
    private final int sw = w, sh = h;
    private final File to = file;

    Save() throws Exception {
      frames.write(extra);
      JSONObject o = new JSONObject().put("name", title).put("w", w).put("h", h).put("active", Math.max(0, Math.min(at, layers.size() - 1))).put("paper", paper).put("format", "CPS/1").put("color", color).put("extra", extra);
      if (!groups.isEmpty()) {
        JSONObject g = new JSONObject();
        for (Map.Entry<Integer, String> e : groups.entrySet()) g.put("" + e.getKey(), new JSONObject().put("name", e.getValue()).put("off", dark.contains(e.getKey())).put("shut", shut.contains(e.getKey())));
        o.put("groups", g);
      }
      JSONArray a = new JSONArray();
      for (Layer l : layers) {
        JSONObject r = new JSONObject().put("name", l.name).put("opacity", l.opacity).put("on", l.on).put("png", l.key);
        if (l.mode != 0) r.put("mode", l.mode);
        if (l.clip) r.put("clip", true);
        if (l.lock) r.put("alpha", true);
        if (l.closed) r.put("locked", true);
        if (l.group != 0) r.put("group", l.group);
        if (l == reference) r.put("reference", true);
        if (l.stay > 1) r.put("stay", l.stay);
        if (l.text != null) r.put("text", l.text);
        if (l.mask != 0) r.put("mask", l.maskKey);
        a.put(r);
        take(l.key, l.id);
        if (l.mask != 0) take(l.maskKey, l.mask);
      }
      meta = o.put("layers", a).toString();
      small = tiny(224);
      large = tiny(640);
    }

    private void take(String key, int id) {
      long copy = cached.contains(key) && to.isFile() ? 0 : Engine.copy(doc, id);
      if (copy == 0 && !(cached.contains(key) && to.isFile())) throw new OutOfMemoryError();
      images.put(key, copy);
    }

    private Bitmap tiny(int side) {
      float k = Math.min(1, side / (float) Math.max(w, h));
      Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)), Bitmap.Config.ARGB_8888);
      Engine.shrink(doc, 0, b);
      return b;
    }

    /** It is in the file. On the main thread. */
    void done() {
      cached.clear();
      cached.addAll(images.keySet());
      saved = ver;
    }

    void drop() {
      for (long c : images.values()) if (c != 0) Engine.pieceFree(c);
      images.clear();
      small.recycle();
      large.recycle();
    }

    /** Not on the main thread. */
    void write() throws Exception {
      File tmp = new File(to + ".tmp"), part = new File(to + ".png");
      try {
        to.getParentFile().mkdirs();
        try (FileOutputStream os = new FileOutputStream(tmp);
            ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(os, 65536));
            ZipFile old = to.exists() ? new ZipFile(to) : null) {
          z.setLevel(0);
          z.putNextEntry(new ZipEntry("project.json"));
          z.write(meta.getBytes("UTF-8"));
          z.closeEntry();
          z.putNextEntry(new ZipEntry("preview.png"));
          ok(small.compress(Bitmap.CompressFormat.PNG, 100, z));
          z.closeEntry();
          z.putNextEntry(new ZipEntry("grande.jpg"));
          Bitmap flat = Bitmap.createBitmap(large.getWidth(), large.getHeight(), Bitmap.Config.ARGB_8888);
          flat.eraseColor(Color.WHITE);
          new Canvas(flat).drawBitmap(large, 0, 0, null);
          ok(flat.compress(Bitmap.CompressFormat.JPEG, 86, z));
          flat.recycle();
          z.closeEntry();
          for (Map.Entry<String, Long> e : images.entrySet()) {
            z.putNextEntry(new ZipEntry(e.getKey()));
            if (e.getValue() != 0) {
              ok(Engine.png(e.getValue(), sw, sh, part.getPath()));
              Engine.pieceFree(e.getValue());
              e.setValue(0L);
              try (InputStream in = new FileInputStream(part)) {
                copy(in, z, 64L * M);
              }
            } else {
              ZipEntry was = old == null ? null : old.getEntry(e.getKey());
              ok(was != null);
              try (InputStream in = old.getInputStream(was)) {
                copy(in, z, 64L * M);
              }
            }
            z.closeEntry();
          }
          z.finish();
          z.flush();
          os.getFD().sync();
        }
        ok(tmp.renameTo(to));
      } finally {
        drop();
        tmp.delete();
        part.delete();
      }
    }
  }

  /** A drawing with another name: here or in a file of its own. Nothing else about it changes. */
  static void rename(File from, File to, String name) throws Exception {
    File tmp = new File(to + ".tmp");
    long when = from.lastModified();
    try {
      try (ZipFile z = new ZipFile(from);
          FileOutputStream os = new FileOutputStream(tmp);
          ZipOutputStream o = new ZipOutputStream(new BufferedOutputStream(os, 65536))) {
        JSONObject about = about(z).put("name", name);
        o.setLevel(0);
        o.putNextEntry(new ZipEntry("project.json"));
        o.write(about.toString().getBytes("UTF-8"));
        o.closeEntry();
        for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements(); ) {
          ZipEntry x = e.nextElement();
          if (x.getName().equals("project.json")) continue;
          o.putNextEntry(new ZipEntry(x.getName()));
          try (InputStream in = z.getInputStream(x)) {
            copy(in, o, 64L * M);
          }
          o.closeEntry();
        }
        o.finish();
        o.flush();
        os.getFD().sync();
      }
      ok(tmp.renameTo(to));
      if (from.equals(to)) to.setLastModified(when);
    } finally {
      tmp.delete();
    }
  }

  /** Writes it once, all of it, right here. */
  void write(File to) throws Exception {
    file = to;
    refresh();
    Save s = new Save();
    s.write();
    s.done();
  }
}
