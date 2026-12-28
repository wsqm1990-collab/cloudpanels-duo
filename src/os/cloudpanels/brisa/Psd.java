package os.cloudpanels.brisa;

import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.T;

/** Drawings in the format that Photoshop, Procreate and nearly all the others open, with their layers. */
final class Psd {
  /** In the order of Work.MODES. */
  private static final String[] KEYS = {
    "norm", "mul ", "dark", "idiv", "lbrn", "dkCl", "lite", "scrn", "div ", "lddg", "lgCl", "over", "sLit", "hLit", "vLit", "lLit", "pLit", "hMix", "diff", "smud", "fsub", "fdiv", "hue ", "sat ", "colr", "lum "
  };

  private Psd() {}

  // ---- Writing -----------------------------------------------------------------------------------

  /** Runs of the same number become short. */
  private static int pack(byte[] in, int from, int n, byte[] out) {
    int i = 0, o = 0;
    while (i < n) {
      int run = 1;
      while (i + run < n && run < 128 && in[from + i + run] == in[from + i]) run++;
      if (run > 2) {
        out[o++] = (byte) (1 - run);
        out[o++] = in[from + i];
        i += run;
        continue;
      }
      int start = i;
      while (i < n && i - start < 128) {
        if (i + 2 < n && in[from + i] == in[from + i + 1] && in[from + i] == in[from + i + 2]) break;
        i++;
      }
      out[o++] = (byte) (i - start - 1);
      System.arraycopy(in, from + start, out, o, i - start);
      o += i - start;
    }
    return o;
  }

  /** One of the colours of a part of a layer; says how long it came out. */
  private static int channel(long copy, int w, int[] b, int which, DataOutputStream out) throws IOException {
    int n = b[2] - b[0], h = b[3] - b[1];
    byte[] row = new byte[w], room = new byte[n + n / 64 + 16];
    ByteArrayOutputStream all = new ByteArrayOutputStream(Math.max(1024, n * h / 8));
    out.writeShort(1);
    for (int y = 0; y < h; y++) {
      Engine.plane(copy, w, b[1] + y, which, row);
      int k = pack(row, b[0], n, room);
      out.writeShort(k);
      all.write(room, 0, k);
    }
    all.writeTo(out);
    return 2 + 2 * h + all.size();
  }

  private static void name(DataOutputStream o, String s) throws IOException {
    byte[] b = s.getBytes("ISO-8859-1");
    int n = Math.min(31, b.length);
    o.writeByte(n);
    o.write(b, 0, n);
    for (int i = n + 1; i % 4 != 0; i++) o.writeByte(0);
    o.writeBytes("8BIMluni");
    int pad = s.length() % 2 * 2;
    o.writeInt(4 + s.length() * 2 + pad);
    o.writeInt(s.length());
    o.writeChars(s);
    for (int i = 0; i < pad; i++) o.writeByte(0);
  }

  /** The line of a layer in the list. */
  private static void record(DataOutputStream o, String name, int[] b, int[] ids, int[] sizes, String key, int opacity, boolean clip, int flags, int group, boolean mask) throws IOException {
    o.writeInt(b[1]);
    o.writeInt(b[0]);
    o.writeInt(b[3]);
    o.writeInt(b[2]);
    o.writeShort(ids.length);
    for (int i = 0; i < ids.length; i++) {
      o.writeShort(ids[i]);
      o.writeInt(sizes[i]);
    }
    o.writeBytes("8BIM" + key);
    o.writeByte(opacity);
    o.writeByte(clip ? 1 : 0);
    o.writeByte(flags);
    o.writeByte(0);
    ByteArrayOutputStream extra = new ByteArrayOutputStream();
    DataOutputStream e = new DataOutputStream(extra);
    if (mask) {
      e.writeInt(20);
      e.writeInt(b[1]);
      e.writeInt(b[0]);
      e.writeInt(b[3]);
      e.writeInt(b[2]);
      e.writeByte(255);
      e.writeByte(0);
      e.writeShort(0);
    } else e.writeInt(0);
    e.writeInt(0);
    name(e, name);
    if (group != 0) {
      e.writeBytes("8BIMlsct");
      e.writeInt(12);
      e.writeInt(group);
      e.writeBytes("8BIMnorm");
    }
    o.writeInt(extra.size());
    extra.writeTo(o);
  }

  static void write(Work d, File to, Out.Step step) throws IOException {
    int w = d.w, h = d.h, n = d.layers.size(), done = 0;
    int[] all = {0, 0, w, h}, none = {0, 0, 0, 0};
    File part = new File(to + ".canais");
    ByteArrayOutputStream list = new ByteArrayOutputStream();
    DataOutputStream rows = new DataOutputStream(list);
    int count = 0;
    try {
      try (DataOutputStream px = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(part), 65536))) {
        if (d.paper) {
          // The colour of the sheet is a layer like the others.
          int[] sizes = new int[3];
          byte[] line = new byte[w], room = new byte[w + w / 64 + 16];
          for (int c = 0; c < 3; c++) {
            Arrays.fill(line, (byte) (d.color >> (16 - 8 * c)));
            int k = pack(line, 0, w, room);
            px.writeShort(1);
            for (int y = 0; y < h; y++) px.writeShort(k);
            for (int y = 0; y < h; y++) px.write(room, 0, k);
            sizes[c] = 2 + 2 * h + k * h;
          }
          record(rows, T.s("Background"), all, new int[] {0, 1, 2}, sizes, "norm", 255, false, 0, 0, false);
          count++;
        }
        int[] four = {-1, 0, 1, 2}, nothing = {2, 2, 2, 2};
        int group = 0;
        for (int i = 0; i <= n; i++) {
          Work.Layer l = i < n ? d.layers.get(i) : null;
          int g = l == null ? 0 : l.group;
          if (g != group) {
            if (group != 0) {
              record(rows, d.groups.get(group), none, four, nothing, "norm", 255, false, d.dark.contains(group) ? 2 : 0, 1, false);
              for (int c = 0; c < 4; c++) px.writeShort(0);
              count++;
            }
            if (g != 0) {
              record(rows, "</Layer group>", none, four, nothing, "norm", 255, false, 0, 3, false);
              for (int c = 0; c < 4; c++) px.writeShort(0);
              count++;
            }
            group = g;
          }
          if (l == null) break;
          int[] b = new int[4];
          Engine.bounds(d.doc, l.id, b);
          boolean mask = l.mask != 0;
          int[] ids = mask ? new int[] {-1, 0, 1, 2, -2} : four, sizes = new int[ids.length];
          long copy = Engine.copy(d.doc, l.id);
          if (copy == 0) throw new OutOfMemoryError();
          try {
            sizes[0] = channel(copy, w, b, 3, px);
            for (int c = 0; c < 3; c++) sizes[c + 1] = channel(copy, w, b, c, px);
          } finally {
            Engine.pieceFree(copy);
          }
          if (mask) {
            copy = Engine.copy(d.doc, l.mask);
            if (copy == 0) throw new OutOfMemoryError();
            try {
              sizes[4] = channel(copy, w, b, 4, px);
            } finally {
              Engine.pieceFree(copy);
            }
          }
          record(rows, l.name, b, ids, sizes, KEYS[l.mode], l.opacity, l.clip && i > 0, (l.on ? 0 : 2) | (l.lock ? 1 : 0), 0, mask);
          count++;
          if (!step.at(++done, n + 1)) throw new InterruptedIOException();
        }
      }
      try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(to), 65536))) {
        int planes = d.paper ? 3 : 4;
        o.writeBytes("8BPS");
        o.writeShort(1);
        o.write(new byte[6]);
        o.writeShort(planes);
        o.writeInt(h);
        o.writeInt(w);
        o.writeShort(8);
        o.writeShort(3);
        o.writeInt(0);
        o.writeInt(28); // How many points in an inch.
        o.writeBytes("8BIM");
        o.writeShort(1005);
        o.writeShort(0);
        o.writeInt(16);
        for (int i = 0; i < 2; i++) {
          o.writeInt(150 << 16);
          o.writeShort(1);
          o.writeShort(1);
        }
        long body = 2 + list.size() + part.length(), info = body + body % 2;
        o.writeInt((int) (info + 4 + 4));
        o.writeInt((int) info);
        o.writeShort(d.paper ? count : -count);
        list.writeTo(o);
        try (FileInputStream in = new FileInputStream(part)) {
          Work.copy(in, o, Long.MAX_VALUE);
        }
        if (body % 2 != 0) o.writeByte(0);
        o.writeInt(0);
        // All together, for those who do not know layers.
        long copy = Engine.copy(d.doc, 0);
        if (copy == 0) throw new OutOfMemoryError();
        try {
          byte[] row = new byte[w], room = new byte[w + w / 64 + 16];
          short[] sizes = new short[planes * h];
          ByteArrayOutputStream px = new ByteArrayOutputStream(w * h / 2);
          for (int c = 0; c < planes; c++)
            for (int y = 0; y < h; y++) {
              Engine.plane(copy, w, y, c, row);
              int k = pack(row, 0, w, room);
              sizes[c * h + y] = (short) k;
              px.write(room, 0, k);
            }
          o.writeShort(1);
          for (short s : sizes) o.writeShort(s);
          px.writeTo(o);
        } finally {
          Engine.pieceFree(copy);
        }
      }
    } finally {
      part.delete();
    }
  }

  // ---- Reading ---------------------------------------------------------------------------------------

  private static final class Row {
    int l, t, r, b, opacity, flags, kind, ml, mt, mr, mb, mfill = -1;
    boolean clip;
    String name = T.s("Layer"), key = "norm";
    int[] ids, sizes;
  }

  static boolean is(File f) {
    try (FileInputStream in = new FileInputStream(f)) {
      byte[] b = new byte[4];
      return in.read(b) == 4 && new String(b, "ISO-8859-1").equals("8BPS");
    } catch (IOException e) {
      return false;
    }
  }

  private static String text(RandomAccessFile f, int n) throws IOException {
    byte[] b = new byte[n];
    f.readFully(b);
    return new String(b, "ISO-8859-1");
  }

  /** The numbers of one colour, apart, w by h of them. */
  private static byte[] unpack(RandomAccessFile f, long at, int size, int w, int h, int fill) throws IOException {
    byte[] out = new byte[w * h];
    if (size < 2) {
      Arrays.fill(out, (byte) fill);
      return out;
    }
    f.seek(at);
    byte[] b = new byte[size];
    f.readFully(b);
    int how = (b[0] & 255) << 8 | b[1] & 255;
    if (how == 0) {
      Work.ok(size - 2 >= out.length);
      System.arraycopy(b, 2, out, 0, out.length);
      return out;
    }
    if (how == 2 || how == 3) {
      try {
        java.util.zip.Inflater z = new java.util.zip.Inflater();
        z.setInput(b, 2, size - 2);
        int n = 0;
        while (n < out.length && !z.finished()) {
          int k = z.inflate(out, n, out.length - n);
          if (k <= 0) break;
          n += k;
        }
        z.end();
      } catch (java.util.zip.DataFormatException e) {
        throw new IOException();
      }
      if (how == 3) for (int y = 0; y < h; y++) for (int x = 1; x < w; x++) out[y * w + x] += out[y * w + x - 1];
      return out;
    }
    Work.ok(how == 1);
    int in = 2 + 2 * h, o = 0;
    for (int y = 0; y < h; y++) {
      int end = in + ((b[2 + 2 * y] & 255) << 8 | b[3 + 2 * y] & 255), line = (y + 1) * w;
      Work.ok(end <= size);
      while (in < end && o < line) {
        int n = b[in++];
        if (n >= 0) {
          n++;
          int k = Math.min(n, Math.min(line - o, end - in));
          System.arraycopy(b, in, out, o, k);
          in += n;
          o += k;
        } else if (n != -128) {
          n = Math.min(1 - n, line - o);
          Work.ok(in < size);
          Arrays.fill(out, o, o + n, b[in++]);
          o += n;
        }
      }
      in = end;
      o = line;
    }
    return out;
  }

  /** A drawing with the layers of the file. Not on the main thread. */
  static Work read(Context c, File file, String title) throws Exception {
    try (RandomAccessFile f = new RandomAccessFile(file, "r")) {
      Work.ok(text(f, 4).equals("8BPS") && f.readShort() == 1);
      f.skipBytes(6);
      int planes = f.readUnsignedShort(), h = f.readInt(), w = f.readInt(), depth = f.readUnsignedShort(), mode = f.readUnsignedShort();
      if (depth != 8 || mode != 3) throw new IOException("cores");
      Work.ok(Work.size(w, h));
      return layers(c, f, w, h, planes, title);
    }
  }

  private static Work layers(Context c, RandomAccessFile f, int w, int h, int planes, String title) throws Exception {
    // After the header: the colours of the mode, the list of resources, and then the layers.
    long at = 26 + 4 + length(f, 26);
    at += 4 + length(f, at);
    long all = length(f, at), end = at + 4 + all;
    List<Row> rows = new ArrayList<>();
    long data = 0;
    if (all > 4 && length(f, at + 4) > 2) {
      f.seek(at + 8);
      int n = Math.abs(f.readShort());
      Work.ok(n <= 400);
      for (int i = 0; i < n; i++) rows.add(row(f));
      data = f.getFilePointer();
    }
    int drawn = 0;
    for (Row r : rows) if (r.kind == 0) drawn++;
    Work d = new Work(c, w, h, title);
    boolean ok = false;
    try {
      d.paper = false;
      if (drawn == 0 || drawn > d.most()) {
        // Too many, or none: the picture of them all.
        flat(d, f, end, planes);
        d.paper = true;
        ok = true;
        return d;
      }
      int group = 0, last = 0;
      Deque<Integer> open = new ArrayDeque<>();
      for (Row r : rows) {
        if (r.kind == 3) {
          open.push(++last);
          if (open.size() == 1) {
            group = last;
            d.groups.put(group, T.s("Group {0}", group));
          }
          for (int s : r.sizes) data += s;
          continue;
        }
        if (r.kind == 1 || r.kind == 2) {
          if (open.size() == 1) {
            d.groups.put(group, r.name);
            if ((r.flags & 2) != 0) d.dark.add(group);
            group = 0;
          }
          if (!open.isEmpty()) open.pop();
          for (int s : r.sizes) data += s;
          continue;
        }
        data = layer(d, f, r, data, group);
      }
      // Without a colour of its own the first layer may be the sheet itself.
      if (d.layers.isEmpty()) d.first(T.s("Layer 1"));
      d.at = d.layers.size() - 1;
      Work.Layer low = d.layers.get(0);
      Integer whole = d.layers.size() > 1 && low.mode == 0 && low.opacity == 255 && low.mask == 0 ? plain(d, low) : null;
      if (whole != null) {
        d.paper = low.on;
        d.color = whole;
        d.drop(low);
      }
      ok = true;
      return d;
    } finally {
      if (!ok) d.close();
    }
  }

  private static long length(RandomAccessFile f, long at) throws IOException {
    f.seek(at);
    return f.readInt() & 0xffffffffL;
  }

  private static Row row(RandomAccessFile f) throws IOException {
    Row r = new Row();
    r.t = f.readInt();
    r.l = f.readInt();
    r.b = f.readInt();
    r.r = f.readInt();
    int n = f.readUnsignedShort();
    Work.ok(n <= 60 && r.r >= r.l && r.b >= r.t && (long) (r.r - r.l) * (r.b - r.t) <= 40L * Work.M);
    r.ids = new int[n];
    r.sizes = new int[n];
    for (int i = 0; i < n; i++) {
      r.ids[i] = f.readShort();
      r.sizes[i] = f.readInt();
      Work.ok(r.sizes[i] >= 0);
    }
    f.skipBytes(4);
    r.key = text(f, 4);
    r.opacity = f.readUnsignedByte();
    r.clip = f.readUnsignedByte() == 1;
    r.flags = f.readUnsignedByte();
    f.skipBytes(1);
    long end = (f.readInt() & 0xffffffffL) + f.getFilePointer();
    long mask = f.readInt() & 0xffffffffL, then = f.getFilePointer() + mask;
    if (mask >= 18) {
      r.mt = f.readInt();
      r.ml = f.readInt();
      r.mb = f.readInt();
      r.mr = f.readInt();
      r.mfill = f.readUnsignedByte();
      if ((f.readUnsignedByte() & 2) != 0) r.mfill = -1; // It is turned off.
    }
    f.seek(then);
    f.seek((f.readInt() & 0xffffffffL) + f.getFilePointer());
    int k = f.readUnsignedByte();
    r.name = text(f, k);
    f.skipBytes((4 - (k + 1) % 4) % 4);
    while (f.getFilePointer() + 12 <= end) {
      String sign = text(f, 4), what = text(f, 4);
      long size = f.readInt() & 0xffffffffL, next = f.getFilePointer() + size + size % 2;
      if (!sign.startsWith("8B")) break;
      if (what.equals("luni")) {
        int m = Math.min(200, f.readInt());
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < m; i++) {
          char x = f.readChar();
          if (x != 0) s.append(x);
        }
        if (s.length() > 0) r.name = s.toString();
      } else if (what.equals("lsct") || what.equals("lsdk")) r.kind = f.readInt();
      f.seek(next);
    }
    if (r.kind < 0 || r.kind > 3) r.kind = 0;
    f.seek(end);
    return r;
  }

  /** One layer goes to its place. Gives where the next one starts. */
  private static long layer(Work d, RandomAccessFile f, Row r, long at, int group) throws Exception {
    Work.Layer l = d.first(r.name.length() > 60 ? r.name.substring(0, 60) : r.name);
    l.on = (r.flags & 2) == 0;
    l.lock = (r.flags & 1) != 0;
    l.opacity = r.opacity;
    l.clip = r.clip && d.layers.size() > 1;
    l.mode = Math.max(0, Arrays.asList(KEYS).indexOf(r.key));
    l.group = group;
    int w = r.r - r.l, h = r.b - r.t;
    byte[][] px = new byte[4][];
    for (int i = 0; i < r.ids.length; i++) {
      int id = r.ids[i];
      if (id >= -1 && id < 3 && w > 0 && h > 0) px[id < 0 ? 3 : id] = unpack(f, at, r.sizes[i], w, h, id < 0 ? 255 : 0);
      else if (id == -2 && r.mfill >= 0 && r.mr > r.ml && r.mb > r.mt) {
        int mw = r.mr - r.ml, mh = r.mb - r.mt;
        Work.ok((long) mw * mh <= 40L * Work.M);
        byte[] m = unpack(f, at, r.sizes[i], mw, mh, 255);
        l.mask = d.room();
        l.markMask();
        put(d, l.mask, m, m, m, null, r.ml, r.mt, mw, mh, r.mfill);
      }
      at += r.sizes[i];
    }
    if (w > 0 && h > 0 && px[0] != null && px[1] != null && px[2] != null) put(d, l.id, px[0], px[1], px[2], px[3], r.l, r.t, w, h, -1);
    return at;
  }

  /** Only what falls on the sheet. around: the grey outside of it; -1: nothing. */
  private static void put(Work d, int id, byte[] r, byte[] g, byte[] b, byte[] a, int x, int y, int w, int h, int around) {
    int l = Math.max(0, x), t = Math.max(0, y), e = Math.min(d.w, x + w), m = Math.min(d.h, y + h);
    if (around >= 0 && around < 255) Engine.layerClear(d.doc, id, Color.rgb(around, around, around));
    if (e <= l || m <= t) return;
    int n = e - l;
    int[] row = new int[n];
    int band = Math.min(128, m - t);
    Bitmap q = Bitmap.createBitmap(n, band, Bitmap.Config.ARGB_8888);
    for (int j = t; j < m; j += band) {
      int k = Math.min(band, m - j);
      if (k < band) {
        q.recycle();
        q = Bitmap.createBitmap(n, k, Bitmap.Config.ARGB_8888);
      }
      for (int v = 0; v < k; v++) {
        int o = (j + v - y) * w + l - x;
        for (int i = 0; i < n; i++, o++) row[i] = (a == null ? 255 : a[o] & 255) << 24 | (r[o] & 255) << 16 | (g[o] & 255) << 8 | b[o] & 255;
        q.setPixels(row, 0, n, 0, v, n, 1);
      }
      Engine.put(d.doc, id, q, l, j);
    }
    q.recycle();
  }

  /** The picture at the end of the file, as a single layer. */
  private static void flat(Work d, RandomAccessFile f, long at, int planes) throws Exception {
    Work.Layer l = d.first(T.s("Image"));
    int w = d.w, h = d.h, n = w * h;
    f.seek(at);
    int how = f.readUnsignedShort();
    byte[][] px = new byte[Math.min(3, planes)][];
    Work.ok(planes >= 3 && how <= 1);
    if (how == 0) {
      for (int c = 0; c < 3; c++) {
        px[c] = new byte[n];
        f.readFully(px[c]);
      }
    } else {
      int[] sizes = new int[planes];
      byte[][] heads = new byte[planes][2 * h];
      for (int c = 0; c < planes; c++) {
        f.readFully(heads[c]);
        for (int y = 0; y < h; y++) sizes[c] += (heads[c][2 * y] & 255) << 8 | heads[c][2 * y + 1] & 255;
      }
      long from = f.getFilePointer();
      File t = File.createTempFile("psd", ".tmp");
      try (RandomAccessFile q = new RandomAccessFile(t, "rw")) {
        for (int c = 0; c < 3; c++) {
          byte[] b = new byte[sizes[c]];
          f.seek(from);
          f.readFully(b);
          from += sizes[c];
          q.seek(0);
          q.writeShort(1);
          q.write(heads[c]);
          q.write(b);
          px[c] = unpack(q, 0, 2 + 2 * h + sizes[c], w, h, 0);
        }
      } finally {
        t.delete();
      }
    }
    put(d, l.id, px[0], px[1], px[2], null, 0, 0, w, h, -1);
    d.at = 0;
  }

  /** The colour of a layer that has only one, everywhere. */
  private static Integer plain(Work d, Work.Layer l) {
    int c = Engine.pick(d.doc, 0, 0, l.id);
    if (c >>> 24 != 255) return null;
    long copy = Engine.copy(d.doc, l.id);
    if (copy == 0) return null;
    try {
      byte[] row = new byte[d.w];
      for (int k = 0; k < 4; k++) {
        int v = k == 3 ? 255 : c >> (16 - 8 * k) & 255;
        for (int y = 0; y < d.h; y++) {
          Engine.plane(copy, d.w, y, k, row);
          for (byte b : row) if ((b & 255) != v) return null;
        }
      }
      return c;
    } finally {
      Engine.pieceFree(copy);
    }
  }
}
