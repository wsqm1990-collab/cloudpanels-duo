package os.cloudpanels.play;

import android.graphics.Bitmap;
import java.io.*;
import java.util.zip.*;

/** A moment of a game on the disk: everything the console had inside, and the picture that was on the screen. */
final class Moment {
  private static final int MARK = 0x434c4a31;

  private Moment() {}

  static File picture(File f) {
    return new File(f.getPath().replaceAll("\\.mom$", ".jpg"));
  }

  /** It takes the place of the one before only when it is whole. */
  static void write(File f, String engine, byte[] state, Bitmap shot) throws IOException {
    f.getParentFile().mkdirs();
    CRC32 sum = new CRC32();
    sum.update(state);
    File part = new File(f.getPath() + ".part");
    Deflater fast = new Deflater(Deflater.BEST_SPEED);
    try (FileOutputStream raw = new FileOutputStream(part)) {
      DataOutputStream out = new DataOutputStream(raw);
      out.writeInt(MARK);
      out.writeUTF(engine);
      out.writeInt(state.length);
      out.writeInt((int) sum.getValue());
      DeflaterOutputStream z = new DeflaterOutputStream(out, fast, 1 << 15);
      z.write(state);
      z.finish();
      out.flush();
      raw.getFD().sync();
    } finally {
      fast.end();
    }
    if (!part.renameTo(f)) throw new IOException("rename");
    if (shot != null) picture(picture(f), shot);
  }

  static void picture(File f, Bitmap b) throws IOException {
    f.getParentFile().mkdirs();
    File part = new File(f.getPath() + ".part");
    try (OutputStream out = new BufferedOutputStream(new FileOutputStream(part))) {
      b.compress(Bitmap.CompressFormat.JPEG, 92, out);
    }
    part.renameTo(f);
  }

  /** Which disc was in, beginning by zero. -1: it does not say. */
  static int disc(File f) {
    if (!f.isFile()) return -1;
    try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
      if (in.readInt() != MARK) return -1;
      String s = in.readUTF();
      int at = s.indexOf('#');
      return at < 0 ? -1 : Integer.parseInt(s.substring(at + 1));
    } catch (IOException | NumberFormatException broken) {
      return -1;
    }
  }

  /** Null: it is not there, it is of another engine, or it is damaged. */
  static byte[] read(File f, String engine) {
    if (!f.isFile()) return null;
    try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(f)))) {
      if (in.readInt() != MARK || !in.readUTF().replaceAll("#\\d+$", "").equals(engine)) return null;
      int n = in.readInt(), sum = in.readInt();
      if (n <= 0 || n > 32 << 20) return null;
      byte[] b = new byte[n];
      new DataInputStream(new InflaterInputStream(in)).readFully(b);
      CRC32 c = new CRC32();
      c.update(b);
      return (int) c.getValue() == sum ? b : null;
    } catch (IOException | OutOfMemoryError broken) {
      return null;
    }
  }

  static void bytes(File f, byte[] b) throws IOException {
    f.getParentFile().mkdirs();
    File part = new File(f.getPath() + ".part");
    try (FileOutputStream out = new FileOutputStream(part)) {
      out.write(b);
      out.getFD().sync();
    }
    if (!part.renameTo(f)) throw new IOException("rename");
  }
}
