package os.cloudpanels.cloude;

import android.content.*;
import android.graphics.*;
import android.location.LocationManager;
import android.os.Build;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.view.*;
import android.widget.*;
import java.util.*;

/** The battery: how it is, how to make it last longer, and how much that really gives on this tablet. */
final class Power {
  private Power() {}

  private static final String[] WAYS = {T.s("Off~3"), T.s("On~3"), T.s("Automatic~3")};
  private static final int[] FROM = {15, 20, 30, 40, 50, 70};

  /** In one line, for the settings. */
  static String state(Context c) {
    int how = Thrift.how(c);
    return how == Thrift.LOW ? T.s("Automatic, from {0}% down", Thrift.from(c)) : WAYS[how];
  }

  /** From the quick panel: on and off with one tap. Who left it by itself is shown the page. */
  static void turn(Kit k, Runnable changed) {
    int how = Thrift.how(k.a);
    if (how == Thrift.LOW) {
      open(k, changed);
      return;
    }
    Thrift.how(k.a, how == Thrift.ALWAYS ? Thrift.NEVER : Thrift.ALWAYS);
    k.toast(how == Thrift.ALWAYS ? T.s("Battery saving off") : T.s("Battery saving on"));
    if (changed != null) changed.run();
  }

  static void open(Kit k, Runnable changed) {
    Kit.Sheet s = k.sheet(T.s("Battery")).wide(560);
    Runnable again = () -> {
      if (!s.on()) return;
      fill(k, s);
      s.fit();
    };
    s.onClose = () -> {
      Thrift.deaf(again);
      Light.free(k.a);
      if (changed != null) changed.run();
    };
    fill(k, s);
    s.show();
    Thrift.hear(again);
  }

  private static void fill(Kit k, Kit.Sheet s) {
    Context c = k.a;
    Runnable again = () -> {
      if (!s.on()) return;
      fill(k, s);
      s.fit();
    };
    LinearLayout in = s.body;
    in.removeAllViews();
    int level = Math.max(0, Bits.battery(c)), how = Thrift.how(c);
    LinearLayout r = k.row();
    k.add(r, new Cell(k, level, Thrift.plugged(), Thrift.on()), 122, 64);
    k.gap(r, 18);
    LinearLayout copy = k.col();
    k.put(copy, k.title(level + "%", 30));
    k.gap(copy, 2);
    k.put(copy, k.text(lasts(level), 14, Ink.MUTED));
    k.add(r, copy, 0, Kit.WRAP, 1);
    k.put(in, r);

    head(k, in, T.s("Battery saving"));
    HorizontalScrollView side = new HorizontalScrollView(c);
    side.setHorizontalScrollBarEnabled(false);
    side.addView(k.tabs(WAYS, null, how, n -> {
      Thrift.how(c, n);
      again.run();
    }));
    k.put(in, side);
    k.gap(in, 11);
    k.put(in, k.text(
        how == Thrift.NEVER ? T.s("Turn it on for the battery to last longer. Nothing gets slower: the processor keeps its full speed.")
            : how == Thrift.ALWAYS ? T.s("It is always saving. Nothing gets slower: the processor keeps its full speed.")
            : T.s("It turns on by itself when the battery gets down to {0}%, and off on the charger. Nothing gets slower: the processor keeps its full speed.", Thrift.from(c)), 14, Ink.MUTED));
    if (how != Thrift.NEVER) {
      LinearLayout l = k.col();
      if (how == Thrift.LOW) {
        k.gap(in, 14);
        List<String> names = new ArrayList<>();
        int at = -1;
        for (int i = 0; i < FROM.length; i++) {
          names.add(FROM[i] + "%");
          if (FROM[i] == Thrift.from(c)) at = i;
        }
        int on = at;
        LinearLayout from = k.col();
        k.setting(from, "battery", T.s("Start saving at"), null, k.select(Thrift.from(c) + "%", () -> k.choose(T.s("Start saving at"), names, on, n -> {
          Thrift.from(c, FROM[n]);
          again.run();
        })));
        k.put(in, from);
      }
      head(k, in, T.s("What it does"));
      boolean light = Thrift.can(c, Thrift.LIGHT) && Thrift.part(c, Thrift.LIGHT);
      part(k, l, Thrift.LIGHT, "sun", T.s("Less light on the screen"), light ? T.s("It is what uses the most battery. Choose how bright it stays:") : T.s("It is what uses the most battery."), again);
      if (light) {
        k.gap(l, 4);
        LinearLayout b = k.row();
        k.gap(b, 54);
        k.add(b, k.slider(T.s("Brightness while saving"), 5, 100, Thrift.light(c), (v, done) -> Thrift.light(k.a, v, done)), 0, 44, 1);
        k.put(l, b);
      }
      part(k, l, Thrift.REST, "moon", T.s("The screen goes dark sooner"), T.s("After 1 minute without a touch. While reading, drawing or writing, after 3. In a game, after 6."), again);
      part(k, l, Thrift.WIFI, "wifi", T.s("Wi-Fi sleeps with the screen"), T.s("It wakes when you turn the screen on. While something is downloading, it waits."), again);
      part(k, l, Thrift.BLUE, "link", T.s("Bluetooth does not stay on for nothing"), T.s("It turns off when nothing is connected for 10 minutes, and comes back when you open Play."), again);
      part(k, l, Thrift.HIDDEN, "clock", T.s("Hidden work waits for the charger"), T.s("Looking for the covers of the games, and saving the next comics."), again);
      k.put(in, l);
    }

    head(k, in, T.s("What this tablet uses"));
    measured(k, in);
    tips(k, in);
  }

  private static void head(Kit k, LinearLayout in, String name) {
    k.gap(in, 22);
    k.put(in, k.strong(name, 13.5f, Ink.LIME));
    k.gap(in, 11);
  }

  private static void part(Kit k, LinearLayout in, int part, String icon, String name, String about, Runnable again) {
    if (!Thrift.can(k.a, part)) return;
    k.setting(in, icon, name, about, k.flip(name, Thrift.part(k.a, part), yes -> {
      Thrift.part(k.a, part, yes);
      // The light has a line of its own, that comes and goes.
      if (part == Thrift.LIGHT) in.post(again);
    }));
  }

  // ---- What was measured ---------------------------------------------------------------------------

  private static String lasts(int level) {
    if (Thrift.plugged()) return T.s("On the charger");
    Gauge g = Thrift.gauge();
    float each = g == null ? -1 : g.rate(Gauge.LIT, Thrift.on());
    if (each <= 0) return T.s("Off the charger");
    return level < each ? T.s("At this pace, less than an hour more") : T.s("At this pace, about {0} h more of use", Math.round(level / each));
  }

  private static void measured(Kit k, LinearLayout in) {
    Gauge g = Thrift.gauge();
    boolean any = false;
    if (g != null)
      for (int kind : new int[] {Gauge.LIT, Gauge.DARK}) {
        float without = g.rate(kind, false), with = g.rate(kind, true), most = Math.max(without, with);
        if (most < 0) continue;
        if (any) k.gap(in, 14);
        any = true;
        k.put(in, k.strong(kind == Gauge.LIT ? T.s("Screen on") : T.s("Screen off"), 15, Ink.TEXT));
        k.gap(in, 7);
        bar(k, in, T.s("Without saving"), without, most, 0xff62748a);
        k.gap(in, 6);
        bar(k, in, T.s("Saving"), with, most, Ink.LIME);
      }
    if (any) k.gap(in, 12);
    float without = g == null ? -1 : g.rate(Gauge.LIT, false), with = g == null ? -1 : g.rate(Gauge.LIT, true);
    k.put(in, k.text(
        without > 0 && with > 0 ? T.s("From full to empty, the battery gives about {0} h of screen without saving, and about {1} h saving. It only counts what was measured here, off the charger.", Math.round(100 / without), Math.round(100 / with))
            : T.s("The tablet measures itself while you use it off the charger. Use it for a while with the saving and for a while without it, and the difference shows up here."),
        14, Ink.MUTED));
  }

  /** Some percent, with one figure after the point when it is little. */
  static String each(float x) {
    return T.s("{0}% an hour", x < 9.95f ? String.format(T.locale, "%.1f", x) : String.valueOf(Math.round(x)));
  }

  private static void bar(Kit k, LinearLayout in, String name, float x, float most, int color) {
    LinearLayout r = k.row();
    k.add(r, k.text(name, 13.5f, Ink.MUTED), 104, -2);
    k.add(r, new Bar(k, x < 0 ? 0 : most <= 0 ? .02f : Math.max(.02f, x / most), color), 0, 12, 1);
    k.gap(r, 12);
    TextView v = k.strong(x < 0 ? T.s("measuring") : each(x), 13.5f, x < 0 ? Ink.DIM : Ink.TEXT);
    v.setGravity(Gravity.RIGHT);
    k.add(r, v, 108, -2);
    k.put(in, r);
  }

  private static final class Bar extends View {
    private final Paint p = new Paint(1);
    private final RectF r = new RectF();
    private final float part;
    private final int color;

    Bar(Kit k, float part, int color) {
      super(k.a);
      this.part = part;
      this.color = color;
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight();
      r.set(0, 0, w, h);
      p.setColor(0xff202d3d);
      c.drawRoundRect(r, h / 2, h / 2, p);
      if (part <= 0) return;
      r.right = Math.max(h, w * part);
      p.setColor(color);
      c.drawRoundRect(r, h / 2, h / 2, p);
    }
  }

  // ---- What only the person can do ------------------------------------------------------------------

  /** What of Android itself uses battery for nothing. Each one appears only when it is so on this tablet. */
  private static void tips(Kit k, LinearLayout in) {
    boolean chip = chipless(k.a), place = place(k.a);
    if (!chip && !place) return;
    head(k, in, T.s("For this tablet"));
    if (chip) {
      k.put(in, k.text(T.s("There is no SIM card in the tablet, and it spends battery looking for a signal. Turn on airplane mode, and then only the Wi-Fi again."), 14, Ink.MUTED));
      k.gap(in, 9);
      k.put(in, k.button(T.s("Open airplane mode"), "tablet", Kit.SECOND, () -> Quick.system(k, Settings.ACTION_AIRPLANE_MODE_SETTINGS)));
    }
    if (chip && place) k.gap(in, 14);
    if (place) {
      k.put(in, k.text(T.s("Android's location is on, and CLOUDE OS does not use it."), 14, Ink.MUTED));
      k.gap(in, 9);
      k.put(in, k.button(T.s("Open the location settings"), "globe", Kit.SECOND, () -> Quick.system(k, Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
    }
  }

  private static boolean chipless(Context c) {
    try {
      TelephonyManager t = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
      return t != null && t.getPhoneType() != TelephonyManager.PHONE_TYPE_NONE && t.getSimState() == TelephonyManager.SIM_STATE_ABSENT
          && Settings.Global.getInt(c.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) == 0;
    } catch (RuntimeException e) {
      return false;
    }
  }

  @SuppressWarnings("deprecation")
  private static boolean place(Context c) {
    if (Build.VERSION.SDK_INT >= 28) return false;
    return Settings.Secure.getInt(c.getContentResolver(), Settings.Secure.LOCATION_MODE, 0) != Settings.Secure.LOCATION_MODE_OFF;
  }

  // ---- Its picture ----------------------------------------------------------------------------------

  /** A battery with what there is in it; and a leaf, while it is being saved. */
  static final class Cell extends View {
    private final Paint p = new Paint(1);
    private final RectF r = new RectF();
    private final Path shape = new Path();
    private final int level;
    private final boolean plugged, saving;
    private final Ink.Glyph leaf;
    private final Path bolt = new Path();

    Cell(Kit k, int level, boolean plugged, boolean saving) {
      super(k.a);
      this.level = level;
      this.plugged = plugged;
      this.saving = saving;
      leaf = k.glyph("leaf", 100, 0xff14210a);
      setContentDescription(T.s("Battery"));
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), line = h * .05f, round = h * .26f, body = w - h * .16f;
      boolean low = level < 15 && !plugged && !saving;
      int from = low ? 0xffff9a66 : 0xffd9f78a, to = low ? 0xffe2583e : 0xff8fc42f;
      p.setStyle(Paint.Style.FILL);
      p.setShader(null);
      p.setColor(0xff101a26);
      r.set(line, line, body - line, h - line);
      c.drawRoundRect(r, round, round, p);
      // The other end of it.
      p.setColor(0xff4a5b70);
      r.set(body + line * .4f, h * .33f, w, h * .67f);
      c.drawRoundRect(r, h * .07f, h * .07f, p);
      // What there is inside.
      float in = line * 2.6f;
      r.set(in, in, body - in, h - in);
      shape.reset();
      shape.addRoundRect(r, round * .72f, round * .72f, Path.Direction.CW);
      c.save();
      c.clipPath(shape);
      p.setShader(new LinearGradient(0, in, 0, h - in, from, to, Shader.TileMode.CLAMP));
      c.drawRect(r.left, r.top, r.left + r.width() * Math.max(4, level) / 100f, r.bottom, p);
      p.setShader(new LinearGradient(0, in, 0, h * .5f, 0x50ffffff, 0x08ffffff, Shader.TileMode.CLAMP));
      c.drawRect(r.left, r.top, r.left + r.width() * Math.max(4, level) / 100f, h * .46f, p);
      p.setShader(null);
      c.restore();
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(line);
      p.setColor(0xff4a5b70);
      r.set(line, line, body - line, h - line);
      c.drawRoundRect(r, round, round, p);
      p.setStyle(Paint.Style.FILL);
      if (!saving && !plugged) return;
      // Over what is full it is dark; over what is empty, light.
      float side = h * .52f, cx = body / 2, cy = h / 2, edge = in + (body - 2 * in) * Math.max(4, level) / 100f;
      for (int k = 0; k < 2; k++) {
        c.save();
        if (k == 0) c.clipRect(0, 0, edge, h);
        else c.clipRect(edge, 0, w, h);
        sign(c, cx, cy, side, k == 0 ? 0xff16230b : Ink.LIME);
        c.restore();
      }
    }

    private void sign(Canvas c, float cx, float cy, float side, int ink) {
      if (saving) {
        leaf.tint(ink);
        c.save();
        c.translate(cx - side / 2, cy - side / 2);
        c.scale(side / leaf.getIntrinsicWidth(), side / leaf.getIntrinsicHeight());
        leaf.draw(c);
        c.restore();
        return;
      }
      float u = side / 24;
      bolt.reset();
      bolt.moveTo(cx + 2 * u, cy - 12 * u);
      bolt.lineTo(cx - 7.5f * u, cy + 1.5f * u);
      bolt.lineTo(cx - .8f * u, cy + 1.5f * u);
      bolt.lineTo(cx - 2 * u, cy + 12 * u);
      bolt.lineTo(cx + 7.5f * u, cy - 1.8f * u);
      bolt.lineTo(cx + .8f * u, cy - 1.8f * u);
      bolt.close();
      p.setColor(ink);
      c.drawPath(bolt, p);
    }
  }
}
