package os.cloudpanels.play;

import java.io.*;
import os.cloudpanels.reader.ArchiveIndex;

/**
 * A comic that was packed as one: a .cb7, or a .cbr made as a block. It opens with what opens the games, here for who reads: what there is
 * in it, one page alone, and all of them out, one after the other.
 */
public final class Sack {
  /** Its bytes, when it is far away. jni.c calls both, by these names. */
  public interface Bytes {
    long size();

    /** How many came, from this place on, up to n. Zero: it is over. */
    int read(long at, byte[] to, int n) throws IOException;
  }

  /** Who receives the files. jni.c calls both, by these names. */
  public interface Each {
    /**
     * Where this one goes: the one before it is whole in its place. Null: it stays. Without letters: that was enough. index: its place
     * among all the files, as in list. size: below zero, nobody knows.
     */
    String where(int index, long size);

    /** How much is out. False: he gave up. */
    boolean out(long done);
  }

  public interface Found {
    void is(String name, long size);
  }

  /** More than this, and it is no comic. */
  private static final int MOST = 20000;

  private Sack() {}

  /** For what is read here and there. */
  public static Bytes blocks(ArchiveIndex.Source s) {
    return new Blocks(s);
  }

  /** Every file in it, in the order they are. here: the file, when it is on the tablet; if not, it is far. */
  public static void list(File here, Bytes far, Found f) throws IOException {
    int[] n = {0};
    int why = Crate.list(paths(here), far, (b, size) -> {
      f.is(Box.text(b), size);
      return ++n[0] < MOST;
    });
    // What came before something strange at the end is still good.
    if (why != 0 && (n[0] == 0 || why == Crate.LOCKED || why == Crate.FAR || why == Crate.MEMORY)) throw said(why);
  }

  /** One of them, by its place in that order. What comes before it, when they are all in a block, has to go by too. */
  public static byte[] one(File here, Bytes far, int which, int size) throws IOException {
    byte[] b = new byte[size];
    int n = Crate.head(paths(here), far, which, b);
    if (n < 0) throw said(-n);
    if (n != size) throw said(Crate.BROKEN);
    return b;
  }

  /** room: where the memory of the very large ones may live. */
  public static void out(File here, Bytes far, File room, Each to) throws IOException {
    Crate.room(room.getPath());
    int why = Crate.each(paths(here), far, to);
    // The RAR from before 2013, made as a block: only the library in Java knows it.
    if (why == Crate.STRANGE && here != null && Older.knows(here)) why = Older.each(here, to);
    if (why == Crate.STOPPED) throw new InterruptedIOException();
    if (why != 0) throw said(why);
  }

  private static String[] paths(File here) {
    return here == null ? null : new String[] {here.getPath()};
  }

  private static IOException said(int why) {
    android.util.Log.w("duo", "fardo " + why + ": " + Crate.said());
    return new IOException(why == Crate.LOCKED ? "pack-password" : why == Crate.STRANGE ? "pack-strange" : why == Crate.MEMORY ? "pack-memory" : why == Crate.ROOM ? "pack-room" : why == Crate.PARTS ? "pack-parts" : "format");
  }
}
