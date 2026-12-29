package os.cloudpanels.play;

import android.graphics.*;
import java.util.*;

/** Só no computador: guarda o que lhe pediram para pintar com o nome. */
final class Glass {
  static final float KNOB = .44f;
  /** Os que foram pintados com o nome, e os que foram pintados sem ele. */
  static final Set<String> named = new HashSet<>(), bare = new HashSet<>();

  Glass(int color) {}

  void key(Canvas c, Layout.Key b, float x, float y, float w, float h, boolean down, boolean name, Typeface strong, Typeface plain) {
    named.remove(b.id);
    bare.remove(b.id);
    (name ? named : bare).add(b.id);
  }

  void halo(Canvas c, float x, float y, float w, float h, float out) {}

  void ring(Canvas c, float x, float y, float size, int held, boolean four, boolean far) {}

  void knob(Canvas c, float x, float y, float size, boolean on, String sign) {}

  void table(Canvas c, float w, float h, RectF glass, float u) {}
}
