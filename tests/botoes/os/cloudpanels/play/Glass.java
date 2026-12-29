package os.cloudpanels.play;

import android.graphics.*;
import java.util.*;

/** Só no computador: guarda o que lhe pediram para pintar com o nome. */
final class Glass {
  static final float KNOB = .52f;
  final int color;
  /** Para que lados o direcional e o analógico foram desenhados, da última vez. */
  static int crossed = -1, ringed = -1;
  /** Os que foram pintados com o nome, e os que foram pintados sem ele. */
  static final Set<String> named = new HashSet<>(), bare = new HashSet<>();

  Glass(int color) {
    this.color = color;
  }

  void cross(Canvas c, float x, float y, float size, int held) {
    crossed = held;
  }

  void beam(Canvas c, float x, float y, float size, int held, float out) {}

  void key(Canvas c, Layout.Key b, float x, float y, float w, float h, boolean down, boolean name, Typeface strong, Typeface plain) {
    named.remove(b.id);
    bare.remove(b.id);
    (name ? named : bare).add(b.id);
  }

  void halo(Canvas c, float x, float y, float w, float h, float out) {}

  void ring(Canvas c, float x, float y, float size, int held, boolean four, boolean far) {
    ringed = held;
  }

  void knob(Canvas c, float x, float y, float size, boolean on, String sign) {}

  void table(Canvas c, float w, float h, RectF glass, float u) {}
}
