package os.cloudpanels.play;

/** The library that reads .7z, .rar and .zip (pack/pack.c), of any size, and also of one that is still far away. */
final class Crate {
  /** Why it did not open: the numbers are the ones of pack.h. */
  static final int BROKEN = 1, LOCKED = 2, PARTS = 3, STRANGE = 4, MEMORY = 5, ROOM = 6, STOPPED = 7, FAR = 8;

  static {
    System.loadLibrary("caixa");
  }

  private Crate() {}

  /** Each file that is inside. size: below zero, it does not say. False: that is enough. */
  interface Listed {
    boolean add(byte[] name, long size);
  }

  // paths: the file, or all of its parts. Without them, the bytes come from far.
  static native int list(String[] paths, Sack.Bytes far, Listed to);

  /** The beginning of one of them. How many bytes came or, below zero, why they did not. */
  static native int head(String[] paths, Sack.Bytes far, int which, byte[] to);

  /** to: where each one goes; null, it stays. */
  static native int out(String[] paths, String[] to, Going going, long all);

  /** The same, also from far, and each one is asked about when its turn comes. */
  static native int each(String[] paths, Sack.Bytes far, Sack.Each to);

  /** Where the memory of the very large ones may live. */
  static native void room(String folder);

  static native String said();
}
