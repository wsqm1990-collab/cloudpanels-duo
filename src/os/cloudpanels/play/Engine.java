package os.cloudpanels.play;

import android.graphics.Bitmap;
import android.view.Surface;

/**
 * The part of the games that is not Java (see /play): it opens an engine and runs it, one picture at a time. Everything is
 * called from the thread of the game, except pad and point, which any thread may call.
 */
final class Engine {
  static {
    System.loadLibrary("jogo");
  }

  private Engine() {}

  /** A choice of the engine, before opening it or with the game running. */
  static native void option(String key, String value);

  /** 0: it opened. 1: the engine did not; 2: the file did not; 3: the engine does not know this game. */
  static native int open(String engine, String game, String system, String saves);

  /** Where to write which piece fell, and at what point of it, if the engine closes the whole process. first: how it begins. */
  static native void fall(String file, String first);

  static native void close();

  /** The disc to begin with, of a list of them. Before open. */
  static native void first(int i, String path);

  /** How many discs the game has, times a thousand, and the one that is in. */
  static native int discs();

  /** Opens the drawer, changes the disc and closes it. */
  static native boolean disc(int i);

  static native void reset();

  static native String name();

  /** Pictures and samples in a second, width over height, the size of the picture, and the bytes of a moment. */
  static native void facts(double[] out);

  /** screen: how many pictures it shows in a second. rate, burst: of the sound. rewind: megabytes for the last moments. */
  static native boolean start(double screen, int rate, int burst, int rewind);

  static native void rest(boolean yes);

  /** One more picture on the screen. True: it is a new one. */
  static native boolean step(int speed, boolean back);

  /** How much the game shakes the controller, in the picture that was made now: 0 to 255. */
  static native int shake();

  /** So many pictures as fast as it goes, with no screen and no sound. */
  static native void run(int n, boolean draw);

  /** Null lets go of the one it has. */
  static native boolean window(Surface s);

  /** Without the graphics chip: slower, and simpler. Before the window comes. */
  static native void plain(boolean yes);

  static native void place(int x, int y, int w, int h);

  static native void look(int filter, boolean glow);

  static native boolean draw();

  /** held: the buttons down now, one bit each. made: the ones that he made, by the order they have in combos. */
  static native void pad(int port, int held, int made);

  /** How far the left stick leans, from -127 to 127, to the right and down; and the right one. Any thread may call it. */
  static native void lean(int x, int y, int rightX, int rightY);

  /**
   * Whether the game listens to the sticks, in bits: 1, now; 2, it turns them on and off by itself; 4, the controller has them.
   * want: 0 or 1 turns them off or on, as the ANALOG button of the controller; -1 only asks.
   */
  static native int analog(int want);

  /** Of each one, in order: how many steps, how many pictures each lasts, what happens while it is held, and its steps. */
  static native void combos(int[] all);

  /** A finger on the picture. */
  static native void point(int v);

  static native boolean keep(byte[] to);

  static native boolean back(byte[] from);

  /** What the cartridge keeps by itself: 0, the battery; 1, the clock. */
  static native byte[] memory(int which);

  static native boolean remind(int which, byte[] from);

  static native int sum(int which);

  /** The last picture, into a bitmap of its size, of the 565 kind. */
  static native boolean shot(Bitmap b);

  /** Played, shown, missed, microseconds of each, how often a moment is kept, how many are, times without sound, how full it is, the end of the way back; and the times that it stood still, of four kinds, the longest and its kind (see Meter in /play/pace.h). */
  static native void meter(int[] out);
}
