package os.cloudpanels.brisa;

import android.graphics.Bitmap;
import android.os.Build;
import java.io.*;

/** The drawing engine, in C (see /native). Boxes come back as left, top, right, bottom. */
public final class Engine {
  public static final int SHAPE = 0, GRAIN = 1, SIZE = 2, HARD = 3, ROUND = 4, ANGLE = 5, FOLLOW = 6, SPACING = 7, SCATTER = 8, COUNT = 9,
      JSIZE = 10, JALPHA = 11, JANGLE = 12, FLOW = 13, OPACITY = 14, GLAZE = 15, GSCALE = 16, GDEPTH = 17, GCONTRAST = 18, GMOVE = 19,
      GHEIGHT = 20, TIN = 21, TOUT = 22, TSIZE = 23, TALPHA = 24, VSIZE = 25, VALPHA = 26, PSIZE = 27, PALPHA = 28, SMOOTH = 29,
      HUE = 30, SAT = 31, VAL = 32, WET = 33, PULL = 34, BLEND = 35, NUMBERS = 36;
  public static final int PAINT = 0, ERASE = 1, SMUDGE = 2, REVEAL = 3;
  public static final int ON = 1, CLIP = 2, LOCK = 4, MOST = 47;
  static final int OPAQUE = 0, GAUSS = 1, MOTION = 2, ZOOM = 3, HSB = 4, BALANCE = 5, CURVES = 6, GRADIENT = 7, NOISE = 8, SHARPEN = 9,
      BLOOM = 10, GLITCH = 11, HALFTONE = 12, FRINGE = 13, RECOLOR = 14, INVERT = 15, LIQUIFY = 16, POSTER = 17;

  static {
    // The faster one, where the processor has NEON; every ARM of these years has, but it is better to look.
    boolean fast = false;
    if (Build.CPU_ABI.startsWith("armeabi"))
      try (BufferedReader in = new BufferedReader(new FileReader("/proc/cpuinfo"))) {
        for (String l; (l = in.readLine()) != null; ) fast |= l.startsWith("Features") && (l + " ").contains(" neon ");
      } catch (IOException e) {
        fast = false;
      }
    boolean done = false;
    if (fast)
      try {
        System.loadLibrary("brisaneon");
        done = true;
      } catch (UnsatisfiedLinkError e) {
        done = false;
      }
    if (!done) System.loadLibrary("brisa");
  }

  private Engine() {}

  public static native void start();

  public static native long open(int w, int h);

  public static native void close(long doc);

  public static native long bytes(long doc);

  public static native int layerNew(long doc);

  public static native int layerCopy(long doc, int id);

  public static native void layerFree(long doc, int id);

  public static native void layerClear(long doc, int id, int color);

  public static native void flip(long doc, int id, boolean across);

  public static native void bounds(long doc, int id, int[] box);

  /** Five numbers for each layer: which, opacity, mode, flags, its mask. paper: 0 for none. */
  public static native void show(long doc, int[] all, int n, int paper);

  public static native void compose(long doc, int l, int t, int r, int b);

  public static native void quick(long doc);

  public static native void view(long doc, Bitmap out, int top, int l, int t, int r, int b, float[] inverse, float zoom, int stripes);

  public static native void strokeBegin(long doc, int layer, int tool, float[] brush, int color, boolean lock, float unit, int seed);

  public static native void strokeTo(long doc, float[] points, int n, int[] box);

  public static native void strokePath(long doc, float[] points, int n, int[] box);

  public static native void strokeEnd(long doc, boolean commit, int[] box);

  public static native void mirror(long doc, int mode, float x, float y, float angle, int n, boolean turned);

  public static native void patchBegin(long doc, int layer);

  public static native void patchTouch(long doc, int l, int t, int r, int b);

  public static native int patchEnd(long doc);

  public static native void patchSwap(long doc, int id, int[] box);

  public static native void patchFree(long doc, int id);

  public static native int patchBytes(long doc, int id);

  public static native void fill(long doc, int layer, int x, int y, int color, int tolerance, int reference, boolean lock, int[] box);

  public static native void fillAll(long doc, int layer, int color, boolean lock, int[] box);

  public static native void eraseAll(long doc, int layer, int[] box);

  public static native int pick(long doc, int x, int y, int layer);

  public static native boolean chosen(long doc);

  public static native void selNone(long doc);

  /** Only inside of this box, without the stripes. */
  public static native void selBox(long doc, int l, int t, int r, int b);

  public static native void selInvert(long doc);

  public static native void selFeather(long doc, float r);

  public static native void selGrow(long doc, int by);

  public static native void selAuto(long doc, int layer, int x, int y, int tolerance, int op);

  public static native void selLayer(long doc, int layer, int op);

  public static native void selBounds(long doc, int[] box);

  public static native void selPut(long doc, Bitmap alpha, int x, int y, int op);

  public static native byte[] selGet(long doc);

  public static native void selSet(long doc, byte[] a);

  public static native void adjBegin(long doc, int layer);

  public static native void adjApply(long doc, int kind, float[] p, byte[] lut, int[] box);

  public static native void adjEnd(long doc, boolean commit, int[] box);

  public static native boolean adjPencil(long doc);

  public static native void cloneFrom(long doc, int layer, int dx, int dy);

  public static native void liquify(long doc, int mode, float x, float y, float dx, float dy, float r, float power, int[] box);

  public static native long lift(long doc, int layer, boolean cut, int[] box);

  public static native void pieceFree(long piece);

  public static native long pieceNew(Bitmap b);

  public static native void pieceTo(long piece, int w, int h, Bitmap out);

  public static native void land(long doc, int layer, long piece, int w, int h, float[] inverse, boolean nearest, int[] box);

  public static native void landMesh(long doc, int layer, long piece, int w, int h, int gw, int gh, float[] xy, boolean nearest, int[] box);

  /** False: no room, and what is left is not good any more. */
  public static native boolean crop(long doc, int x, int y, int w, int h);

  public static native boolean scale(long doc, int w, int h);

  public static native void shrink(long doc, int layer, Bitmap out);

  /** The whole of it, at half or at a quarter of its size: it is ready, and is only copied. */
  public static native boolean glance(long doc, Bitmap out);

  public static native void some(long doc, int from, int to, int paper, Bitmap out);

  public static native void put(long doc, int layer, Bitmap b, int x, int y);

  public static native void get(long doc, int layer, Bitmap out);

  public static native long copy(long doc, int layer);

  public static native boolean png(long copy, int w, int h, String path);

  public static native void plane(long copy, int w, int y, int which, byte[] out);

  /** Moving pictures: an MP4, or a GIF. The bitmaps must have the size said here. */
  public static native long filmOpen(String path, int w, int h, int fps, boolean gif);

  public static native boolean filmShot(long film, Bitmap b, int ticks);

  public static native boolean filmClose(long film, boolean commit);

  /** What goes behind the voice that reads. See sound.h. */
  public static native long soundNew();

  public static native void soundFree(long sound);

  public static native void soundScene(long sound, String mood, int intensity, String place);

  public static native void soundSet(long sound, boolean music, boolean effects);

  public static native float soundPlay(long sound, String name, int intensity);

  public static native void soundDuck(long sound, boolean on);

  public static native void soundStop(long sound, float time);

  public static native boolean soundBusy(long sound);

  public static native int soundFill(long sound, short[] to, int n);

  public static native void preview(float[] brush, int color, Bitmap out, boolean wave);

  public static native void texture(boolean grain, int which, Bitmap out);

  /** From a password to a key: PBKDF2 with HMAC-SHA-512, 64 bytes. It takes a second or two. */
  public static native byte[] stretch(byte[] password, byte[] salt, int turns);

  /** One try at the sum MEGA asks for. */
  public static native int cash(byte[] token, int n);

  /** A shape or a paper from a picture, in one of the places after the ones of the app. */
  public static native boolean tip(boolean grain, int place, byte[] px);
}
