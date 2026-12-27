package os.cloudpanels.notes;

import android.graphics.*;
import java.io.*;
import java.util.*;

/** A page written by hand. It keeps the way of the pen, not the picture: it can be erased, moved and enlarged as it was. */
final class Page {
  /** The page in its own points. In a tablet that stands, it fills the screen. */
  static final int W = 1000, H = 1600;
  static final int PEN = 0, INK = 1, PENCIL = 2, MARKER = 3;
  private static final int SIGN = 0x43455031;
  private static final int MOST = 20000;

  /** One stroke. */
  static final class Mark {
    int kind, color;
    float size;
    /** Points of the screen for each one of the page, when it was made: its speed counts. */
    float zoom = .6f;
    /** x, y, how strong, and when, four by four. */
    float[] p;
    final RectF box = new RectF();

    int count() {
      return p.length / 4;
    }

    void measure() {
      box.set(p[0], p[1], p[0], p[1]);
      for (int i = 4; i < p.length; i += 4) box.union(p[i], p[i + 1]);
      box.inset(-size, -size);
    }

    Mark copy() {
      Mark m = new Mark();
      m.kind = kind;
      m.color = color;
      m.size = size;
      m.zoom = zoom;
      m.p = p.clone();
      m.box.set(box);
      return m;
    }

    void move(Matrix by, float times) {
      float[] q = new float[p.length / 2];
      for (int i = 0; i < q.length / 2; i++) {
        q[2 * i] = p[4 * i];
        q[2 * i + 1] = p[4 * i + 1];
      }
      by.mapPoints(q);
      for (int i = 0; i < q.length / 2; i++) {
        p[4 * i] = q[2 * i];
        p[4 * i + 1] = q[2 * i + 1];
      }
      size *= times;
      zoom /= times;
      measure();
    }
  }

  /** Typed words. */
  static final class Words {
    String text = "";
    float x, y, w = 500, size = 34;
    int color;

    Words copy() {
      Words t = new Words();
      t.text = text;
      t.x = x;
      t.y = y;
      t.w = w;
      t.size = size;
      t.color = color;
      return t;
    }
  }

  final List<Mark> marks = new ArrayList<>();
  final List<Words> words = new ArrayList<>();
  /** What is printed under the ink. */
  int paper = Paper.LINES, tint;
  /** Changes since it was read, and those already in the file. */
  int version, saved;

  boolean empty() {
    return marks.isEmpty() && words.isEmpty();
  }

  static Page read(File f) throws IOException {
    Page g = new Page();
    if (!f.isFile()) return g;
    try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(f), 32768))) {
      if (in.readInt() != SIGN) throw new IOException();
      g.paper = in.readUnsignedByte();
      g.tint = in.readUnsignedByte();
      int n = in.readInt();
      if (n < 0 || n > MOST) throw new IOException();
      for (int i = 0; i < n; i++) {
        Mark m = new Mark();
        m.kind = in.readUnsignedByte();
        m.color = in.readInt();
        m.size = in.readFloat();
        m.zoom = in.readFloat();
        int k = in.readInt();
        if (k < 1 || k > 200000) throw new IOException();
        m.p = new float[k * 4];
        float t = 0;
        for (int j = 0; j < k; j++) {
          m.p[4 * j] = in.readShort() / 16f;
          m.p[4 * j + 1] = in.readShort() / 16f;
          m.p[4 * j + 2] = in.readUnsignedByte() / 255f;
          t += in.readUnsignedByte();
          m.p[4 * j + 3] = t;
        }
        m.measure();
        g.marks.add(m);
      }
      n = in.readInt();
      if (n < 0 || n > 2000) throw new IOException();
      for (int i = 0; i < n; i++) {
        Words w = new Words();
        w.text = in.readUTF();
        w.x = in.readFloat();
        w.y = in.readFloat();
        w.w = in.readFloat();
        w.size = in.readFloat();
        w.color = in.readInt();
        g.words.add(w);
      }
    }
    return g;
  }

  /** All of it as bytes; quick, so that the writing down can be done apart. */
  byte[] bytes() throws IOException {
    ByteArrayOutputStream b = new ByteArrayOutputStream(16384);
    DataOutputStream o = new DataOutputStream(b);
    o.writeInt(SIGN);
    o.writeByte(paper);
    o.writeByte(tint);
    o.writeInt(marks.size());
    for (Mark m : marks) {
      o.writeByte(m.kind);
      o.writeInt(m.color);
      o.writeFloat(m.size);
      o.writeFloat(m.zoom);
      int n = m.count();
      o.writeInt(n);
      float t = 0;
      for (int i = 0; i < n; i++) {
        o.writeShort(Math.max(-32768, Math.min(32767, Math.round(m.p[4 * i] * 16))));
        o.writeShort(Math.max(-32768, Math.min(32767, Math.round(m.p[4 * i + 1] * 16))));
        o.writeByte(Math.round(m.p[4 * i + 2] * 255));
        int d = Math.max(0, Math.min(255, Math.round(m.p[4 * i + 3] - t)));
        t += d;
        o.writeByte(d);
      }
    }
    o.writeInt(words.size());
    for (Words w : words) {
      o.writeUTF(w.text);
      o.writeFloat(w.x);
      o.writeFloat(w.y);
      o.writeFloat(w.w);
      o.writeFloat(w.size);
      o.writeInt(w.color);
    }
    o.flush();
    return b.toByteArray();
  }

  static void write(File to, byte[] b) throws IOException {
    File t = new File(to + ".part");
    to.getParentFile().mkdirs();
    try (FileOutputStream o = new FileOutputStream(t)) {
      o.write(b);
      o.getFD().sync();
    }
    if (!t.renameTo(to)) throw new IOException();
  }
}
