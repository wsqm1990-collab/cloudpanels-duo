package os.cloudpanels.brisa;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.*;

/** Choosing colours: by a wheel, by a field, by what goes well together, by numbers, or from palettes. */
final class Colors {
  private static final String[] TABS = {T.s("Disc"), T.s("Classic"), T.s("Harmony"), T.s("Value"), T.s("Palettes")};
  private static final String[] RULES = {T.s("Complementary"), T.s("Split complementary"), T.s("Analogous"), T.s("Triadic"), T.s("Tetradic")};
  private static final int[][] TURNS = {{180}, {150, 210}, {-30, 30}, {120, 240}, {90, 180, 270}};
  private final Table a;
  private final Kit k;
  private Panel w;
  private LinearLayout in;
  private final float[] hsv = new float[3];
  private int tab;
  private View now, field;
  private Row last;
  private Runnable moved = () -> {};

  Colors(Table a) {
    this.a = a;
    k = a.k;
    tab = a.p.getInt("abaCores", 0);
    Color.colorToHSV(a.color, hsv);
  }

  void show(View from) {
    w = new Panel(a, T.s("Colors"), from, 398);
    now = new View(a) {
      private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

      protected void onDraw(Canvas c) {
        float h = getHeight(), r = h / 2f - k.dp(3);
        p.setColor(a.second);
        c.drawCircle(getWidth() - r - k.dp(2), h / 2, r * .78f, p);
        p.setColor(0xff17212e);
        c.drawCircle(r + k.dp(3), h / 2, r + k.dp(2.5f), p);
        p.setColor(a.color);
        c.drawCircle(r + k.dp(3), h / 2, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0x66ffffff);
        p.setStrokeWidth(k.dp(1.2f));
        c.drawCircle(r + k.dp(3), h / 2, r, p);
        p.setStyle(Paint.Style.FILL);
      }
    };
    now.setContentDescription(T.s("Swap with the second color"));
    k.act(now, () -> {
      int c = a.color;
      a.paint(a.second);
      a.second = c;
      from();
    });
    k.add(w.head, now, 66, 38);
    k.gap(w.head, 8);
    in = w.body;
    fill();
    w.onClose = a::keepTools;
    w.show();
  }

  private void from() {
    float h = hsv[0];
    Color.colorToHSV(a.color, hsv);
    if (hsv[1] == 0) hsv[0] = h; // Greys have no hue of their own: the last one stays.
    fill();
  }

  /** By hsv, from one of the fields. */
  private void set() {
    a.paint(Color.HSVToColor(hsv));
    now.invalidate();
    moved.run();
  }

  private void take(int c) {
    a.paint(c);
    from();
  }

  private void fill() {
    in.removeAllViews();
    HorizontalScrollView tabs = new HorizontalScrollView(a);
    tabs.setHorizontalScrollBarEnabled(false);
    tabs.addView(k.tabs(TABS, null, tab, n -> {
      tab = n;
      a.p.edit().putInt("abaCores", n).apply();
      fill();
    }));
    k.put(in, tabs);
    k.gap(in, 12);
    moved = () -> {};
    field = null;
    if (tab == 0) {
      field = new Wheel();
      k.add(in, field, -1, 300);
    } else if (tab == 1) {
      field = new Field();
      k.add(in, field, -1, 210);
      k.gap(in, 6);
      Kit.Slider h = w.dial(in, T.s("Hue"), 0, 360, Math.round(hsv[0]), "°", (v, up) -> slide(0, v)), s = w.dial(in, T.s("Saturation"), 0, 100, Math.round(hsv[1] * 100), "%", (v, up) -> slide(1, v / 100f)), b = w.dial(in, T.s("Brightness"), 0, 100, Math.round(hsv[2] * 100), "%", (v, up) -> slide(2, v / 100f));
      moved = () -> {
        h.set(Math.round(hsv[0]));
        s.set(Math.round(hsv[1] * 100));
        b.set(Math.round(hsv[2] * 100));
        field.invalidate();
      };
    } else if (tab == 2) harmony();
    else if (tab == 3) numbers();
    else {
      palettes();
      w.fit();
      return;
    }
    k.gap(in, 12);
    if (!a.recent.isEmpty()) {
      k.put(in, k.text(T.s("Used recently"), 12.5f, Ink.DIM));
      k.gap(in, 7);
      last = new Row(new ArrayList<>(a.recent.subList(0, Math.min(10, a.recent.size()))), 10, null);
      k.put(in, last);
    }
    w.fit();
  }

  private void slide(int i, float v) {
    if (hsv[i] == v) return;
    hsv[i] = v;
    a.paint(Color.HSVToColor(hsv));
    now.invalidate();
    if (field != null) field.invalidate();
  }

  // ---- Fields ----------------------------------------------------------------------------------------

  private abstract class Touch extends View {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Touch() {
      super(a);
    }

    void knob(Canvas c, float x, float y, int color, float r) {
      p.setShader(null);
      p.setStyle(Paint.Style.FILL);
      p.setColor(0x60000000);
      c.drawCircle(x, y + k.dp(1), r + k.dp(1.5f), p);
      p.setColor(0xffffffff);
      c.drawCircle(x, y, r + k.dp(1), p);
      p.setColor(color);
      c.drawCircle(x, y, r - k.dp(2), p);
    }

    abstract void at(float x, float y, boolean down);

    public boolean onTouchEvent(MotionEvent e) {
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
      if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) return true;
      at(e.getX(), e.getY(), e.getActionMasked() == MotionEvent.ACTION_DOWN);
      invalidate();
      return true;
    }
  }

  /** Saturation across, brightness up. */
  private void shade(Canvas c, Paint p, RectF r, float round) {
    p.setStyle(Paint.Style.FILL);
    p.setShader(new LinearGradient(r.left, 0, r.right, 0, Color.WHITE, Color.HSVToColor(new float[] {hsv[0], 1, 1}), Shader.TileMode.CLAMP));
    c.drawRoundRect(r, round, round, p);
    p.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0x00000000, 0xff000000, Shader.TileMode.CLAMP));
    c.drawRoundRect(r, round, round, p);
    p.setShader(null);
  }

  /** The hues in a ring, and the rest inside it. */
  private final class Wheel extends Touch {
    private final RectF r = new RectF();
    private boolean ring;
    private Shader hues;

    Wheel() {
      setContentDescription(T.s("Color disc"));
    }

    private float out() {
      return Math.min(getWidth(), getHeight()) / 2f - k.dp(6);
    }

    protected void onDraw(Canvas c) {
      float x = getWidth() / 2f, y = getHeight() / 2f, o = out(), t = k.dp(30);
      if (hues == null) {
        int[] v = new int[13];
        for (int i = 0; i < 13; i++) v[i] = Color.HSVToColor(new float[] {i * 30 % 360, 1, 1});
        hues = new SweepGradient(x, y, v, null);
      }
      p.setShader(hues);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(t);
      c.drawCircle(x, y, o - t / 2, p);
      float s = (o - t - k.dp(10)) * .707f;
      r.set(x - s, y - s, x + s, y + s);
      shade(c, p, r, k.dp(14));
      double q = Math.toRadians(hsv[0]);
      knob(c, x + (float) Math.cos(q) * (o - t / 2), y + (float) Math.sin(q) * (o - t / 2), Color.HSVToColor(new float[] {hsv[0], 1, 1}), k.dp(14));
      knob(c, r.left + r.width() * hsv[1], r.bottom - r.height() * hsv[2], a.color, k.dp(13));
    }

    protected void onSizeChanged(int w, int h, int ow, int oh) {
      hues = null;
    }

    void at(float x, float y, boolean down) {
      float dx = x - getWidth() / 2f, dy = y - getHeight() / 2f;
      if (down) ring = Math.hypot(dx, dy) > out() - k.dp(36);
      if (ring) hsv[0] = (float) ((Math.toDegrees(Math.atan2(dy, dx)) + 360) % 360);
      else {
        hsv[1] = Math.max(0, Math.min(1, (x - r.left) / r.width()));
        hsv[2] = Math.max(0, Math.min(1, (r.bottom - y) / r.height()));
      }
      set();
    }
  }

  private final class Field extends Touch {
    private final RectF r = new RectF();

    Field() {
      setContentDescription(T.s("Saturation and brightness"));
    }

    protected void onDraw(Canvas c) {
      r.set(k.dp(4), k.dp(4), getWidth() - k.dp(4), getHeight() - k.dp(4));
      shade(c, p, r, k.dp(12));
      knob(c, r.left + r.width() * hsv[1], r.bottom - r.height() * hsv[2], a.color, k.dp(13));
    }

    void at(float x, float y, boolean down) {
      hsv[1] = Math.max(0, Math.min(1, (x - r.left) / r.width()));
      hsv[2] = Math.max(0, Math.min(1, (r.bottom - y) / r.height()));
      set();
    }
  }

  // ---- What goes together ---------------------------------------------------------------------------------

  private void harmony() {
    int rule = Math.max(0, Math.min(RULES.length - 1, a.p.getInt("harmonia", 0)));
    LinearLayout r = k.row();
    k.push(r);
    k.add(r, k.select(RULES[rule], () -> k.choose(T.s("Harmony"), Arrays.asList(RULES), rule, n -> {
      a.p.edit().putInt("harmonia", n).apply();
      fill();
    })), -2, -2);
    k.put(in, r);
    k.gap(in, 6);
    int[] turns = TURNS[rule];
    Row along = new Row(new ArrayList<Integer>(), turns.length + 1, null);
    field =
        new Touch() {
          private Shader hues, white;
          private float from = -1;

          float out() {
            return Math.min(getWidth(), getHeight()) / 2f - k.dp(16);
          }

          protected void onDraw(Canvas c) {
            float x = getWidth() / 2f, y = getHeight() / 2f, o = out();
            if (hues == null) {
              int[] v = new int[13];
              for (int i = 0; i < 13; i++) v[i] = Color.HSVToColor(new float[] {i * 30 % 360, 1, 1});
              hues = new SweepGradient(x, y, v, null);
              white = new RadialGradient(x, y, o, 0xffffffff, 0x00ffffff, Shader.TileMode.CLAMP);
            }
            p.setStyle(Paint.Style.FILL);
            p.setShader(hues);
            c.drawCircle(x, y, o, p);
            p.setShader(white);
            c.drawCircle(x, y, o, p);
            p.setShader(null);
            p.setColor((int) (255 * (1 - hsv[2])) << 24);
            c.drawCircle(x, y, o, p);
            for (int t : turns) spot(c, x, y, o, hsv[0] + t, false);
            spot(c, x, y, o, hsv[0], true);
          }

          private void spot(Canvas c, float x, float y, float o, float h, boolean main) {
            double q = Math.toRadians(h);
            knob(c, x + (float) Math.cos(q) * o * hsv[1], y + (float) Math.sin(q) * o * hsv[1], Color.HSVToColor(new float[] {(h + 720) % 360, hsv[1], hsv[2]}), k.dp(main ? 14 : 11));
          }

          void at(float x, float y, boolean down) {
            float dx = x - getWidth() / 2f, dy = y - getHeight() / 2f, h = (float) ((Math.toDegrees(Math.atan2(dy, dx)) + 360) % 360);
            if (down) {
              // Whichever of them is nearer to the finger is the one that moves.
              from = 0;
              float best = off(h, hsv[0]);
              for (int t : turns)
                if (off(h, hsv[0] + t) < best - 8) {
                  best = off(h, hsv[0] + t);
                  from = t;
                }
            }
            hsv[0] = (h - from + 720) % 360;
            hsv[1] = Math.min(1, (float) Math.hypot(dx, dy) / out());
            set();
          }

          private float off(float h, float g) {
            float d = Math.abs(h - g) % 360;
            return Math.min(d, 360 - d);
          }
        };
    field.setContentDescription(T.s("Harmony disc"));
    k.add(in, field, -1, 264);
    Kit.Slider b = w.dial(in, T.s("Brightness"), 0, 100, Math.round(hsv[2] * 100), "%", (v, up) -> {
      slide(2, v / 100f);
      moved.run();
    });
    moved = () -> {
      List<Integer> c = new ArrayList<>();
      c.add(a.color);
      for (int t : turns) c.add(Color.HSVToColor(new float[] {(hsv[0] + t + 720) % 360, hsv[1], hsv[2]}));
      along.set(c);
    };
    moved.run();
    k.gap(in, 6);
    k.put(in, along);
  }

  // ---- By numbers ---------------------------------------------------------------------------------------------

  private void numbers() {
    String[] rgb = {T.s("Red"), T.s("Green"), T.s("Blue")}, light = {T.s("Hue"), T.s("Saturation"), T.s("Brightness")};
    Kit.Slider[] s = new Kit.Slider[6];
    EditText hex = k.field("", String.format("%06X", a.color & 0xffffff), android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 7);
    boolean[] quiet = {false};
    Runnable show = () -> {
      quiet[0] = true;
      s[0].set(Math.round(hsv[0]));
      s[1].set(Math.round(hsv[1] * 100));
      s[2].set(Math.round(hsv[2] * 100));
      s[3].set(Color.red(a.color));
      s[4].set(Color.green(a.color));
      s[5].set(Color.blue(a.color));
      if (!hex.hasFocus()) hex.setText(String.format("%06X", a.color & 0xffffff));
      quiet[0] = false;
    };
    for (int i = 0; i < 3; i++) {
      int n = i;
      s[i] = w.dial(in, light[i], 0, i == 0 ? 360 : 100, 0, i == 0 ? "°" : "%", (v, up) -> {
        if (quiet[0]) return;
        hsv[n] = n == 0 ? v : v / 100f;
        a.paint(Color.HSVToColor(hsv));
        now.invalidate();
        show.run();
      });
    }
    k.gap(in, 6);
    k.rule(in);
    k.gap(in, 6);
    for (int i = 0; i < 3; i++) {
      int n = i;
      s[3 + i] = w.dial(in, rgb[i], 0, 255, 0, "", (v, up) -> {
        if (quiet[0]) return;
        int[] c = {Color.red(a.color), Color.green(a.color), Color.blue(a.color)};
        c[n] = v;
        a.paint(Color.rgb(c[0], c[1], c[2]));
        Color.colorToHSV(a.color, hsv);
        now.invalidate();
        show.run();
      });
    }
    show.run();
    k.gap(in, 6);
    LinearLayout r = k.row();
    k.add(r, k.text(T.s("Hexadecimal   #"), 14, Ink.MUTED), -2, -2);
    k.gap(r, 8);
    k.add(r, hex, 0, 46, 1);
    k.put(in, r);
    Runnable read = () -> {
      String v = hex.getText().toString().trim().replace("#", "");
      if (v.matches("[0-9a-fA-F]{6}")) take(Color.parseColor("#" + v));
      else hex.setError(T.s("Six characters, 0 to F"));
    };
    k.enter(hex, read);
  }

  // ---- Palettes ---------------------------------------------------------------------------------------------------

  private static final Object[][] OURS = {
    {T.s("Brisa"), new int[] {0xff1b1430, 0xff3b1d2c, 0xff7a2f2c, 0xffc4502f, 0xfff07f3c, 0xffffa85c, 0xffffd08a, 0xfffff0cf, 0xff2b4a63, 0xff4f86a0, 0xff9cc7cf, 0xffe9f3ee}},
    {T.s("Classic comic"), new int[] {0xff101820, 0xffffffff, 0xffe03a2f, 0xfff6c21c, 0xff2467b3, 0xff3aa655, 0xfff08a24, 0xff8f4a9e, 0xfff7c9a8, 0xff8d5a3b, 0xff7fc4e8, 0xffb8b8b8}},
    {T.s("Skin tones"), new int[] {0xfffde4d0, 0xfff8cdb0, 0xffeeb08c, 0xffd8936c, 0xffb9744f, 0xff96583a, 0xff72402a, 0xff4e2a1d, 0xffe88f86, 0xffb85a57, 0xff7a3440, 0xff3a1b22}},
    {T.s("City at night"), new int[] {0xff0b1026, 0xff16204a, 0xff2a3a7c, 0xff5a4fa0, 0xff9a5bb0, 0xffe06aa0, 0xffff9a7a, 0xffffd36e, 0xff1f6f78, 0xff38b2ac, 0xff9ce8df, 0xffeef2ff}},
    {T.s("Forest"), new int[] {0xff0f1f17, 0xff1f3d2b, 0xff2f6143, 0xff4c8b52, 0xff86b45a, 0xffc7d77a, 0xfff2efb8, 0xff6b4a2f, 0xff9b7146, 0xffd0a874, 0xff3f7f8c, 0xffa7d3d8}},
    {T.s("Neon"), new int[] {0xff0a0a12, 0xff1e1b3a, 0xffff2e88, 0xffff7ab8, 0xff7b2ff7, 0xff4d8dff, 0xff16e0ff, 0xff2affa0, 0xffc7ff3d, 0xffffe53d, 0xffff8a1f, 0xffffffff}},
    {T.s("Grays"), new int[] {0xff000000, 0xff17191c, 0xff2e3237, 0xff474c53, 0xff626870, 0xff7e858e, 0xff9aa1aa, 0xffb5bbc3, 0xffced3d9, 0xffe3e6ea, 0xfff3f5f7, 0xffffffff}}
  };

  static JSONArray saved(android.content.SharedPreferences p) {
    try {
      String s = p.getString("paletas", "");
      if (!s.isEmpty()) return new JSONArray(s);
      JSONArray all = new JSONArray();
      for (Object[] o : OURS) {
        JSONArray c = new JSONArray();
        for (int x : (int[]) o[1]) c.put(x);
        all.put(new JSONObject().put("nome", o[0]).put("cores", c));
      }
      return all;
    } catch (JSONException broken) {
      return new JSONArray();
    }
  }

  private void keep(JSONArray all) {
    a.p.edit().putString("paletas", all.toString()).apply();
    fill();
  }

  private void palettes() {
    LinearLayout r = k.row();
    k.add(r, k.button(T.s("New"), "plus", Kit.SECOND, () -> k.ask(T.s("New palette"), T.s("Name"), T.s("Palette"), T.s("Create"), s -> add(s, new ArrayList<>(Collections.singletonList(a.color))))), 0, 44, 1);
    k.gap(r, 9);
    k.add(r, k.button(T.s("From this drawing"), "image", Kit.SECOND, () -> add(a.called(), drawing())), 0, 44, 1.5f);
    k.put(in, r);
    JSONArray all = saved(a.p);
    for (int i = 0; i < all.length(); i++) {
      JSONObject o = all.optJSONObject(i);
      JSONArray c = o == null ? null : o.optJSONArray("cores");
      if (c == null) continue;
      int n = i;
      k.gap(in, 14);
      LinearLayout h = k.row();
      k.add(h, k.one(k.strong(o.optString("nome"), 14, Ink.TEXT)), 0, -2, 1);
      k.add(h, k.icon("plus", T.s("Put the current color in {0}", o.optString("nome")), 17, Ink.MUTED, 0, () -> {
        c.put(a.color);
        keep(all);
      }), 40, 34);
      k.add(h, k.icon("more", T.s("{0} options", o.optString("nome")), 18, Ink.MUTED, 0, () -> options(all, n)), 40, 34);
      k.put(in, h);
      k.gap(in, 5);
      List<Integer> colors = new ArrayList<>();
      for (int j = 0; j < c.length(); j++) colors.add(c.optInt(j) | 0xff000000);
      k.put(in, new Row(colors, 10, at -> k.confirm(T.s("Remove this color?"), T.s("It leaves the palette {0}.", o.optString("nome")), T.s("Remove"), Kit.MAIN, () -> {
        c.remove(at);
        keep(all);
      })));
    }
  }

  private void add(String name, List<Integer> colors) {
    join(a.p, name, colors);
    fill();
  }

  /** One more palette, above the others. */
  static void join(android.content.SharedPreferences p, String name, List<Integer> colors) {
    try {
      JSONArray all = saved(p), next = new JSONArray(), c = new JSONArray();
      for (int x : colors) c.put(x);
      next.put(new JSONObject().put("nome", name.trim().isEmpty() ? T.s("Palette") : name.trim()).put("cores", c));
      for (int i = 0; i < all.length(); i++) next.put(all.get(i));
      p.edit().putString("paletas", next.toString()).apply();
    } catch (JSONException never) {
      return; // Plain numbers and a name.
    }
  }

  private void options(JSONArray all, int n) {
    JSONObject o = all.optJSONObject(n);
    Kit.Sheet s = k.sheet(o.optString("nome"));
    s.go(T.s("Rename"), "edit", Kit.SECOND, () -> k.ask(T.s("Palette name"), T.s("Name"), o.optString("nome"), T.s("Save"), v -> {
      try {
        o.put("nome", v.trim());
      } catch (JSONException never) {
        return;
      }
      keep(all);
    }));
    s.go(T.s("Delete the palette"), "trash", Kit.DANGER, () -> {
      all.remove(n);
      keep(all);
    });
    s.show();
  }

  /** The colours that stand out in the drawing. */
  private List<Integer> drawing() {
    Bitmap b = a.glance(72);
    if (b == null) return new ArrayList<>();
    Map<Integer, int[]> many = new HashMap<>();
    for (int y = 0; y < b.getHeight(); y++)
      for (int x = 0; x < b.getWidth(); x++) {
        int c = b.getPixel(x, y);
        if (c >>> 24 < 200) continue;
        int key = (c >> 20 & 15) << 8 | (c >> 12 & 15) << 4 | c >> 4 & 15;
        int[] s = many.get(key);
        if (s == null) many.put(key, s = new int[4]);
        s[0]++;
        s[1] += Color.red(c);
        s[2] += Color.green(c);
        s[3] += Color.blue(c);
      }
    b.recycle();
    List<int[]> l = new ArrayList<>(many.values());
    Collections.sort(l, (p, q) -> q[0] - p[0]);
    List<Integer> out = new ArrayList<>();
    for (int near = 60; out.size() < 12 && near > 10; near -= 12)
      for (int[] s : l) {
        int c = Color.rgb(s[1] / s[0], s[2] / s[0], s[3] / s[0]);
        boolean twin = false;
        for (int o : out) twin |= Math.abs(Color.red(o) - Color.red(c)) + Math.abs(Color.green(o) - Color.green(c)) + Math.abs(Color.blue(o) - Color.blue(c)) < near;
        if (!twin && out.size() < 12) out.add(c);
      }
    if (out.isEmpty()) out.add(a.color);
    float[] p = new float[3], q = new float[3];
    Collections.sort(out, (x, y) -> {
      Color.colorToHSV(x, p);
      Color.colorToHSV(y, q);
      return Float.compare(p[2], q[2]);
    });
    return out;
  }

  private interface At {
    void it(int n);
  }

  /** Little squares of colour, one row under the other. */
  private final class Row extends View {
    private List<Integer> of;
    private final int across;
    private final At held;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float x, y;

    Row(List<Integer> of, int across, At held) {
      super(a);
      this.of = of;
      this.across = across;
      this.held = held;
      setContentDescription(T.s("Colors"));
      setClickable(true);
      setOnClickListener(v -> {
        int n = at();
        if (n >= 0 && n < this.of.size()) take(this.of.get(n));
      });
      if (held != null)
        setOnLongClickListener(v -> {
          int n = at();
          if (n >= 0 && n < this.of.size()) held.it(n);
          return true;
        });
    }

    void set(List<Integer> of) {
      this.of = of;
      invalidate();
    }

    private int at() {
      float s = getWidth() / (float) across;
      return (int) (y / Math.min(s, k.dp(44))) * across + (int) (x / s);
    }

    protected void onMeasure(int ws, int hs) {
      int w = MeasureSpec.getSize(ws), s = Math.min(w / across, k.dp(44)), n = Math.max(1, (Math.max(of.size(), 1) + across - 1) / across);
      setMeasuredDimension(w, s * n);
    }

    public boolean onTouchEvent(MotionEvent e) {
      x = e.getX();
      y = e.getY();
      return super.onTouchEvent(e);
    }

    protected void onDraw(Canvas c) {
      float s = getWidth() / (float) across, h = Math.min(s, k.dp(44));
      for (int i = 0; i < of.size(); i++) {
        float l = i % across * s, t = i / across * h;
        r.set(l + k.dp(2), t + k.dp(2), l + s - k.dp(2), t + h - k.dp(2));
        p.setStyle(Paint.Style.FILL);
        p.setColor(of.get(i));
        c.drawRoundRect(r, k.dp(7), k.dp(7), p);
        boolean on = (of.get(i) & 0xffffff) == (a.color & 0xffffff);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(k.dp(on ? 2.4f : 1));
        p.setColor(on ? k.accent : 0x33ffffff);
        c.drawRoundRect(r, k.dp(7), k.dp(7), p);
      }
    }
  }
}
