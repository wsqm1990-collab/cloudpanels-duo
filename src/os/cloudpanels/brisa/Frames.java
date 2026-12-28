package os.cloudpanels.brisa;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.*;

/** Drawings that move: each layer by itself, or each group, is a picture; the neighbours are seen through. */
final class Frames {
  static final String[] LOOPS = {T.s("Loop"), T.s("Back and forth"), T.s("Once")};
  private final Work d;
  boolean on, back, front;
  int fps = 10, loop, skins = 1, strength = 45;

  Frames(Work d) {
    this.d = d;
  }

  void read(JSONObject o) {
    JSONObject a = o.optJSONObject("anim");
    if (a == null) return;
    on = a.optBoolean("on");
    back = a.optBoolean("back");
    front = a.optBoolean("front");
    fps = Math.max(1, Math.min(24, a.optInt("fps", 10)));
    loop = Math.max(0, Math.min(2, a.optInt("loop")));
    skins = Math.max(0, Math.min(6, a.optInt("skins", 1)));
    strength = Math.max(5, Math.min(90, a.optInt("strength", 45)));
  }

  void write(JSONObject o) throws JSONException {
    if (!on && !o.has("anim")) return;
    o.put("anim", new JSONObject().put("on", on).put("back", back).put("front", front).put("fps", fps).put("loop", loop).put("skins", skins).put("strength", strength));
  }

  /** The pictures, first to last: the places of their layers, lowest and highest. */
  List<int[]> all() {
    List<int[]> v = new ArrayList<>();
    for (int i = 0; i < d.layers.size(); i++) {
      int g = d.layers.get(i).group, j = i;
      while (g != 0 && j + 1 < d.layers.size() && d.layers.get(j + 1).group == g) j++;
      // What is clipped to the one below goes with it.
      while (g == 0 && j + 1 < d.layers.size() && d.layers.get(j + 1).clip && d.layers.get(j + 1).group == 0) j++;
      v.add(new int[] {i, j});
      i = j;
    }
    return v;
  }

  /** The one with the layer in use. */
  int now() {
    List<int[]> v = all();
    for (int i = 0; i < v.size(); i++) if (d.at >= v.get(i)[0] && d.at <= v.get(i)[1]) return i;
    return 0;
  }

  /** The first that moves, and the one after the last. */
  int[] range(int n) {
    int from = back && n > 1 ? 1 : 0, to = front && n > from + 1 ? n - 1 : n;
    return new int[] {from, to};
  }

  int stay(int[] f) {
    int most = 1;
    for (int i = f[0]; i <= f[1]; i++) most = Math.max(most, d.layers.get(i).stay);
    return most;
  }

  /** How much of each layer is seen with this picture on the screen. skins: its neighbours too. */
  int[] parts(int at, boolean through) {
    List<int[]> v = all();
    int[] r = range(v.size()), p = new int[d.layers.size()];
    for (int i = 0; i < v.size(); i++) {
      boolean fixed = i < r[0] || i >= r[1];
      int far = Math.abs(i - at), k = i == at || fixed ? 100 : through && far <= skins && at >= r[0] && at < r[1] ? Math.max(4, strength * (skins + 1 - far) / (skins + 1) + strength / (skins + 1)) : 0;
      for (int j = v.get(i)[0]; j <= v.get(i)[1]; j++) p[j] = k;
    }
    return p;
  }

  /** In the order they are played: each once. */
  private List<Integer> order(boolean whole) {
    int[] r = range(all().size());
    List<Integer> o = new ArrayList<>();
    for (int i = r[0]; i < r[1]; i++) o.add(i);
    if (whole && loop == 1) for (int i = r[1] - 2; i > r[0]; i--) o.add(i);
    return o;
  }

  /** The animation in a file. Not on the main thread, and with nobody drawing. */
  static boolean film(Work d, File f, boolean gif, Out.Step step) throws IOException {
    Frames m = d.frames;
    List<int[]> all = m.all();
    List<Integer> order = m.order(true);
    float k = Math.min(1, (gif ? 560f : 1080f) / Math.max(d.w, d.h));
    int w = Math.max(16, Math.round(d.w * k)) & ~1, h = Math.max(16, Math.round(d.h * k)) & ~1;
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    long film = Engine.filmOpen(f.getPath(), w, h, m.fps, gif);
    boolean ok = false;
    int time = 0;
    for (int i : order) time += m.stay(all.get(i));
    // Films do not go round by themselves: a short one is told a few times.
    int turns = gif || m.loop == 2 || order.size() < 2 ? 1 : Math.max(1, (int) Math.ceil(m.fps * 8f / time)), n = 0;
    try {
      if (film == 0) throw new IOException();
      for (int t = 0; t < turns; t++)
        for (int i : order) {
          d.show(m.parts(i, false));
          b.eraseColor(0);
          Engine.some(d.doc, 0, d.layers.size(), d.paper ? d.color | 0xff000000 : gif ? 0 : Color.WHITE, b);
          if (!Engine.filmShot(film, b, m.stay(all.get(i)))) throw new IOException();
          if (!step.at(++n, turns * order.size())) return false;
        }
      ok = true;
    } finally {
      if (film != 0 && !Engine.filmClose(film, ok)) ok = false;
      d.show();
      b.recycle();
    }
    return ok;
  }

  // ---- The strip below the sheet ------------------------------------------------------------------------

  /** The pictures side by side, and the button that makes them move. */
  static final class Strip extends LinearLayout {
    private final Atelier a;
    private final Kit k;
    private final Work d;
    private final Frames m;
    private final LinearLayout row;
    private final HorizontalScrollView scroll;
    private final ImageView go;
    private boolean asked;

    Strip(Atelier a) {
      super(a);
      this.a = a;
      k = a.k;
      d = a.d;
      m = d.frames;
      setOrientation(HORIZONTAL);
      setGravity(Gravity.CENTER_VERTICAL);
      setClickable(true);
      setBackgroundColor(0xf00f1722);
      k.pad(this, 6, 5);
      go = k.icon("play", T.s("Play the animation"), 25, Ink.ONLIME, Ink.WARM, this::play);
      go.setBackground(Ink.touch(k.density, Ink.WARM, 23, 0));
      k.add(this, go, 46, 46);
      k.gap(this, 8);
      scroll = new HorizontalScrollView(a);
      scroll.setHorizontalScrollBarEnabled(false);
      row = k.row();
      scroll.addView(row);
      k.add(this, scroll, 0, -1, 1);
      k.gap(this, 6);
      k.add(this, k.icon("plus", T.s("New frame"), 22, Ink.WARM, 0, this::add), 42, 46);
      k.add(this, k.icon("settings", T.s("Animation settings"), 21, Ink.MUTED, 0, this::options), 42, 46);
      fill();
    }

    /** Something changed. Not at every touch. */
    void later() {
      if (asked) return;
      asked = true;
      postDelayed(() -> {
        asked = false;
        if (!a.ended && getParent() != null) fill();
      }, 350);
    }

    private void fill() {
      int x = scroll.getScrollX(), now = m.now(), side = k.dp(48);
      row.removeAllViews();
      List<int[]> all = m.all();
      int[] r = m.range(all.size());
      float s = Math.min(side / (float) d.w, side / (float) d.h);
      View mine = null;
      for (int i = 0; i < all.size(); i++) {
        int[] f = all.get(i);
        LinearLayout c = k.pad(k.col(), 3, 3);
        c.setGravity(Gravity.CENTER);
        boolean fixed = i < r[0] || i >= r[1];
        c.setBackground(Ink.touch(k.density, i == now ? 0xff33291f : 0xff172230, 9, i == now ? Ink.WARM : 0xff263345));
        ImageView v = new ImageView(a);
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(d.w * s)), Math.max(1, Math.round(d.h * s)), Bitmap.Config.ARGB_8888), q = null;
        b.eraseColor(d.paper ? d.color | 0xff000000 : 0xffe9edf2);
        Canvas o = new Canvas(b);
        for (int j = f[0]; j <= f[1]; j++) {
          Work.Layer l = d.layers.get(j);
          if (!l.on) continue;
          if (l.thumb == null || l.seen != l.version || l.thumb.getWidth() != Math.max(1, Math.round(d.w * k.dp(52) * 1f / Math.max(d.w, d.h)))) {
            float z = k.dp(52) / (float) Math.max(d.w, d.h);
            l.thumb = Bitmap.createBitmap(Math.max(1, Math.round(d.w * z)), Math.max(1, Math.round(d.h * z)), Bitmap.Config.ARGB_8888);
            Engine.shrink(d.doc, l.id, l.thumb);
            l.seen = l.version;
          }
          o.drawBitmap(l.thumb, null, new Rect(0, 0, b.getWidth(), b.getHeight()), new Paint(Paint.FILTER_BITMAP_FLAG));
        }
        v.setImageBitmap(b);
        k.add(c, v, 48, 44);
        int stay = m.stay(f);
        TextView t = k.strong(fixed ? (i < r[0] ? T.s("background") : T.s("foreground")) : (i - r[0] + 1) + (stay > 1 ? T.s(" ×{0}", stay) : ""), 10.5f, i == now ? Ink.WARM : Ink.DIM);
        k.add(c, t, -2, -2);
        c.setContentDescription(T.s("Frame {0}", i + 1));
        k.act(c, () -> {
          if (m.now() == all.indexOf(f)) {
            one(f);
            return;
          }
          a.quiet();
          d.at = f[1];
          d.masking = false;
          a.slate.all();
          a.update();
          fill();
        });
        k.add(row, c, -2, -2);
        k.gap(row, 6);
        if (i == now) mine = c;
      }
      View at = mine;
      scroll.post(() -> {
        scroll.scrollTo(x, 0);
        if (at != null && (at.getLeft() < x || at.getRight() > x + scroll.getWidth())) scroll.smoothScrollTo(at.getLeft() - scroll.getWidth() / 2 + at.getWidth() / 2, 0);
      });
    }

    private void changed() {
      a.slate.all();
      a.did();
      fill();
    }

    private void add() {
      a.quiet();
      if (d.full()) {
        k.toast(T.s("This canvas holds {0} layers.", d.most()));
        return;
      }
      try {
        d.begin();
        d.at = m.all().get(m.now())[1];
        d.add(d.fresh()).group = 0;
        d.end();
      } catch (OutOfMemoryError e) {
        d.end();
        k.toast(T.s("Not enough memory for another frame."));
      }
      changed();
    }

    /** What one picture can do. */
    private void one(int[] f) {
      Panel w = new Panel(a, T.s("Frame"), null, 320);
      w.dial(w.body, T.s("Stays on the screen for"), 1, 24, m.stay(f), T.s(" beat(s)"), (n, up) -> {
        if (!up) return;
        d.order();
        for (int i = f[0]; i <= f[1]; i++) d.layers.get(i).stay = n;
        a.did();
        fill();
      });
      if (f[0] == f[1]) w.line("copy", T.s("Duplicate"), null, () -> {
        if (d.full()) {
          k.toast(T.s("This canvas holds {0} layers.", d.most()));
          return;
        }
        try {
          d.begin();
          d.copy(d.layers.get(f[0]));
          d.end();
        } catch (OutOfMemoryError e) {
          d.end();
        }
        changed();
      });
      w.line("back", T.s("One place earlier"), null, () -> shift(f, -1));
      w.line("next", T.s("One place later"), null, () -> shift(f, 1));
      if (m.all().size() > 1) w.line("trash", T.s("Delete"), null, () -> {
        d.begin();
        for (int i = f[1]; i >= f[0]; i--) d.remove(d.layers.get(i));
        d.end();
        changed();
      });
      w.show();
    }

    private void shift(int[] f, int by) {
      List<int[]> all = m.all();
      int i = 0;
      while (i < all.size() && all.get(i)[0] != f[0]) i++;
      int to = i + by;
      if (to < 0 || to >= all.size()) return;
      int[] low = by < 0 ? all.get(to) : f, high = by < 0 ? f : all.get(to);
      // The higher one goes below the lower one.
      d.begin();
      int n = high[1] - high[0] + 1;
      for (int j = 0; j < n; j++) {
        Work.Layer l = d.layers.get(high[0] + j);
        d.move(l, low[0] + j, l.group);
      }
      d.end();
      changed();
    }

    private void options() {
      a.quiet();
      Panel w = new Panel(a, T.s("Animation"), null, 350);
      w.dial(w.body, T.s("Frames per second"), 1, 24, m.fps, "", (n, up) -> m.fps = n);
      w.dial(w.body, T.s("Neighbors shown"), 0, 6, m.skins, "", (n, up) -> {
        m.skins = n;
        if (up) a.slate.all();
      });
      w.dial(w.body, T.s("Strength of the neighbors"), 5, 90, m.strength, "%", (n, up) -> {
        m.strength = n;
        if (up) a.slate.all();
      });
      k.gap(w.body, 8);
      tabs(w.body);
      k.gap(w.body, 6);
      k.setting(w.body, null, T.s("The first one is the background"), T.s("It stays still behind all of them."), k.flip(T.s("The first one is the background"), m.back, yes -> {
        m.back = yes;
        a.slate.all();
        fill();
      }));
      k.setting(w.body, null, T.s("The last one stays in front"), T.s("It stays still over all of them."), k.flip(T.s("The last one stays in front"), m.front, yes -> {
        m.front = yes;
        a.slate.all();
        fill();
      }));
      k.gap(w.body, 6);
      w.line("film", T.s("Export as video"), null, () -> Out.make(a, Out.MP4));
      w.line("image", T.s("Export as GIF"), null, () -> Out.make(a, Out.GIF));
      w.line("close", T.s("Close the animation"), T.s("The frames stay as layers."), () -> {
        m.on = false;
        d.version++;
        a.slate.all();
        a.strip();
      });
      w.onClose = () -> d.version++;
      w.show();
    }

    private void tabs(LinearLayout in) {
      in.addView(k.tabs(LOOPS, null, m.loop, n -> {
        int at = -1;
        for (int i = 0; i < in.getChildCount(); i++) if (in.getChildAt(i).getTag() == "voltas") at = i;
        m.loop = n;
        if (at < 0) return;
        in.removeViewAt(at);
        LinearLayout room = k.col();
        tabs(room);
        View v = room.getChildAt(0);
        room.removeView(v);
        in.addView(v, at);
      }));
      in.getChildAt(in.getChildCount() - 1).setTag("voltas");
    }

    // ---- Moving ------------------------------------------------------------------------------------------

    private void play() {
      if (a.slate.mode instanceof Show) {
        a.quiet();
        return;
      }
      a.quiet();
      List<Integer> order = m.order(true);
      if (order.size() < 2) {
        k.toast(T.s("Draw at least two frames. The + makes the next one."));
        return;
      }
      try {
        a.mode(new Show(order));
        go.setImageDrawable(k.glyph("pause", 25, Ink.ONLIME));
      } catch (OutOfMemoryError e) {
        k.toast(T.s("Not enough memory to play. Export as video to watch it."));
      }
    }

    private final class Show implements Slate.Mode {
      private final Bitmap[] pics;
      private final int[] stays;
      private final List<Integer> order;
      private final long from = SystemClock.uptimeMillis();
      private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
      private int time;

      Show(List<Integer> order) {
        this.order = order;
        List<int[]> all = m.all();
        pics = new Bitmap[all.size()];
        stays = new int[all.size()];
        float s = Math.min(1, Math.min(620, a.slate.zoom * Math.max(d.w, d.h) * 1.1f) / Math.max(d.w, d.h));
        int w = Math.max(1, Math.round(d.w * s)), h = Math.max(1, Math.round(d.h * s));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        try {
          for (int i : order) {
            stays[i] = m.stay(all.get(i));
            time += stays[i];
            if (pics[i] != null) continue;
            d.show(m.parts(i, false));
            b.eraseColor(0);
            Engine.some(d.doc, 0, d.layers.size(), d.paper ? d.color | 0xff000000 : Color.WHITE, b);
            pics[i] = b.copy(Bitmap.Config.RGB_565, false);
          }
        } finally {
          b.recycle();
          d.show();
        }
      }

      public void draw(Canvas c) {
        int t = (int) ((SystemClock.uptimeMillis() - from) * m.fps / 1000);
        boolean end = m.loop == 2 && t >= time;
        t = end ? time - 1 : t % time;
        int i = 0;
        while (t >= stays[order.get(i)]) t -= stays[order.get(i++)];
        Bitmap b = pics[order.get(i)];
        Matrix q = new Matrix();
        q.setScale(d.w / (float) b.getWidth(), d.h / (float) b.getHeight());
        q.postConcat(a.slate.to);
        c.drawBitmap(b, q, p);
        if (end) a.handler.post(a::quiet);
        else a.slate.postInvalidateDelayed(Math.max(15, 1000 / m.fps / 2));
      }

      public void down(float x, float y) {}

      public void move(float x, float y) {}

      public void up(float x, float y) {
        a.quiet();
      }

      public void cancel() {}

      public void close() {
        a.mode(null);
        go.setImageDrawable(k.glyph("play", 25, Ink.ONLIME));
        for (Bitmap b : pics) if (b != null) b.recycle();
      }
    }
  }
}
