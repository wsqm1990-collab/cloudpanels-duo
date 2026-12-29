package os.cloudpanels.play;

import android.graphics.*;

/** Só no computador: a pintura não interessa a este ensaio. */
final class Skin {
  static final int GLOW = 22;

  int key(Machine m, int i, int n) {
    return 0;
  }

  int combo(int n) {
    return 0;
  }

  void body(Canvas c, float w, float h, RectF glass, float u, String name, Typeface face) {}

  void halo(Canvas c, float x, float y, float w, float h, float out) {}

  void beam(Canvas c, float x, float y, float size, int held, float out) {}

  void cross(Canvas c, float x, float y, float size, int held) {}

  void well(Canvas c, float x, float y, float size, int held) {}

  void cap(Canvas c, float x, float y, float size, boolean on) {}

  void round(Canvas c, float x, float y, float size, int face, String s, Typeface type, boolean down) {}

  void pill(Canvas c, float x, float y, float w, float h, String s, Path icon, Typeface type, boolean down) {}

  void pill(Canvas c, float x, float y, float w, float h, String s, Path icon, Typeface type, boolean down, int own) {}

  void lamp(Canvas c, float x, float y, float u, boolean on) {}
}
