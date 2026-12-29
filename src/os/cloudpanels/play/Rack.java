package os.cloudpanels.play;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/** Every console side by side, also the ones that have no game yet. A tap leaves on the shelf only the games of that one; another, all of them again. */
final class Rack extends LinearLayout {
  interface Pick {
    /** Null: all of them. */
    void at(Machine m);
  }

  private static final Map<String, Bitmap> icons = new HashMap<>();

  Rack(Kit k, Map<Machine, Integer> many, Machine on, Pick pick) {
    super(k.a);
    setOrientation(VERTICAL);
    Machine[] all = Machine.values();
    int across = k.width() >= 900 ? 10 : k.width() >= 420 ? 5 : 3;
    LinearLayout r = null;
    for (int i = 0; i < all.length; i++) {
      if (i % across == 0) {
        if (r != null) k.gap(this, 8);
        k.put(this, r = k.row());
      } else k.gap(r, 8);
      Machine m = all[i];
      k.add(r, one(k, m, many.get(m), m == on, () -> pick.at(m == on ? null : m)), 0, 88, 1);
    }
    for (int i = all.length; i % across != 0; i++) {
      k.gap(r, 8);
      k.add(r, new Space(k.a), 0, 1, 1);
    }
  }

  private static View one(Kit k, Machine m, Integer many, boolean on, Runnable go) {
    int n = many == null ? 0 : many;
    FrameLayout f = new FrameLayout(k.a);
    f.setBackground(Ink.touch(k.density, on ? Ink.alpha(Ink.LIME, .12f) : 0xff101a26, 13, on ? Ink.alpha(Ink.LIME, .5f) : 0xff243143));
    LinearLayout l = k.pad(k.col(), 4, 11, 4, 0);
    l.setGravity(Gravity.CENTER_HORIZONTAL);
    ImageView i = new ImageView(k.a);
    i.setImageBitmap(icon(k, m));
    i.setImageAlpha(n > 0 ? 255 : 120);
    k.add(l, i, 54, 40);
    k.gap(l, 8);
    TextView t = k.fit(on ? k.strong(m.title(), 12.5f, Ink.LIME) : k.text(m.title(), 12.5f, n > 0 ? 0xffd7e0ea : Ink.MUTED));
    t.setGravity(Gravity.CENTER);
    k.add(l, t, -1, -2);
    f.addView(l, new FrameLayout.LayoutParams(-1, -1));
    if (n > 0) {
      TextView c = k.strong(String.valueOf(n), 11.5f, on ? Ink.LIME : Ink.MUTED);
      c.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
      FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT);
      at.setMargins(0, k.dp(6), k.dp(9), 0);
      f.addView(c, at);
    } else {
      ImageView plus = new ImageView(k.a);
      plus.setImageDrawable(k.glyph("plus", 14, Ink.DIM));
      FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(k.dp(14), k.dp(14), Gravity.TOP | Gravity.RIGHT);
      at.setMargins(0, k.dp(7), k.dp(7), 0);
      f.addView(plus, at);
    }
    f.setContentDescription(n > 0 ? m.title() : T.s("{0}, no games yet", m.title()));
    k.act(f, go);
    f.setSelected(on);
    return f;
  }

  /** A cartridge of the console with a plain label, of its colour. */
  private static Bitmap icon(Kit k, Machine m) {
    int w = k.dp(54), h = k.dp(40);
    String key = m.id + w;
    Bitmap b = icons.get(key);
    if (b != null) return b;
    b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Bitmap label = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(label);
    Paint p = new Paint(7);
    p.setShader(new LinearGradient(0, 0, 60, 120, Skin.light(m.color, .3f), Skin.dark(m.color, .35f), Shader.TileMode.CLAMP));
    c.drawRect(0, 0, 120, 120, p);
    p.setShader(null);
    p.setColor(0x38ffffff);
    c.drawCircle(38, 44, 26, p);
    Cart.paint(new Canvas(b), w, h, m, label, "", k.semi);
    icons.put(key, b);
    return b;
  }
}
