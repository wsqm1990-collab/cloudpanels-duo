package os.cloudpanels.cloude;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import java.util.*;

/** The look of CLOUDE OS, which is the one of CloudPanels: its colours, its letters and its icons. */
public final class Ink {
  private Ink() {}

  public static final int BG = 0xff0e151f,
      DEEP = 0xff0a111a,
      SURFACE = 0xff172230,
      RAISED = 0xff1b2736,
      SOFT = 0xff131c27,
      LINE = 0xff293442,
      FAINT = 0xff222d3a,
      TEXT = 0xfff3f5f8,
      MUTED = 0xffa6b3c4,
      DIM = 0xff8593a7,
      LIME = 0xffc5ef62,
      BRIGHT = 0xffd3fa80,
      ONLIME = 0xff16200d,
      WARM = 0xffffa06a,
      SKY = 0xff8fd3ff,
      PAPER = 0xfff5efe1,
      INKBLUE = 0xff1e3468,
      RED = 0xffff919d;

  // ---- Letters ---------------------------------------------------------------------

  private static final Map<String, Typeface> faces = new HashMap<>();

  private static synchronized Typeface face(Context c, String file) {
    Typeface t = faces.get(file);
    if (t == null) {
      try {
        t = Typeface.createFromAsset(c.getAssets(), file);
      } catch (RuntimeException missing) {
        t = Typeface.DEFAULT;
      }
      faces.put(file, t);
    }
    return t;
  }

  public static Typeface text(Context c) {
    return face(c, "texto.otf");
  }

  public static Typeface medium(Context c) {
    return face(c, "medio.otf");
  }

  public static Typeface semi(Context c) {
    return face(c, "forte.otf");
  }

  public static Typeface title(Context c) {
    return face(c, "titulo.otf");
  }

  /** Only figures, all of the same width. */
  public static Typeface clock(Context c) {
    return face(c, "relogio.otf");
  }

  /** The letters of the covers and of the balloons, which are also the ones for what is written on a drawing. */
  public static Typeface impact(Context c) {
    return face(c, "impacto.ttf");
  }

  static Typeface balloon(Context c) {
    return face(c, "balaoforte.ttf");
  }

  // ---- Shapes ----------------------------------------------------------------------

  public static int mix(int a, int b, float t) {
    int r = 0;
    for (int s = 0; s < 32; s += 8) {
      int x = a >>> s & 255, y = b >>> s & 255;
      r |= Math.round(x + (y - x) * t) << s;
    }
    return r;
  }

  public static int alpha(int color, float part) {
    return color & 0xffffff | Math.round((color >>> 24) * part) << 24;
  }

  public static GradientDrawable box(float density, int fill, float radius, int line) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(fill);
    g.setCornerRadius(radius * density);
    if (line != 0) g.setStroke(Math.max(1, Math.round(density)), line);
    return g;
  }

  /** A box that answers to the finger. */
  public static Drawable touch(float density, int fill, float radius, int line) {
    StateListDrawable s = new StateListDrawable();
    int press = (fill >>> 24) < 40 ? 0x22c5ef62 : fill == LIME ? 0xffa9d34a : mix(fill, 0xffffffff, .13f) | 0xff000000;
    s.addState(new int[] {android.R.attr.state_pressed}, box(density, press, radius, line));
    s.addState(new int[] {-android.R.attr.state_enabled}, box(density, alpha(fill, .45f), radius, line == 0 ? 0 : alpha(line, .5f)));
    // Where the arrows of a controller or of a keyboard are.
    s.addState(new int[] {android.R.attr.state_focused, android.R.attr.state_window_focused}, box(density, fill, radius, BRIGHT));
    s.addState(new int[0], box(density, fill, radius, line));
    return s;
  }

  // ---- Icons -----------------------------------------------------------------------

  private static final Map<String, String> ICONS = new HashMap<>();

  private static void i(String name, String d) {
    ICONS.put(name, d);
  }

  static {
    // The ones of CloudPanels.
    i("library", "M5.5 4h3A1.5 1.5 0 0 1 10 5.5v13A1.5 1.5 0 0 1 8.5 20h-3A1.5 1.5 0 0 1 4 18.5v-13A1.5 1.5 0 0 1 5.5 4ZM15.5 4h3A1.5 1.5 0 0 1 20 5.5v13A1.5 1.5 0 0 1 18.5 20h-3A1.5 1.5 0 0 1 14 18.5v-13A1.5 1.5 0 0 1 15.5 4ZM7 8v3m10-3v3");
    i("reading", "M6 3h12v18l-6-4-6 4V3Z");
    i("collections", "M4 8h16v11a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V8Zm2-4h12M3 8h18M9 12h6");
    i("assistant", "m12 3 2.3 6.7L21 12l-6.7 2.3L12 21l-2.3-6.7L3 12l6.7-2.3L12 3Z");
    i("settings", "M4 7h9.5M18 7h2M4 17h2M10.5 17H20M4 12h16" + circle(15.8f, 7, 2.2f) + circle(8.2f, 17, 2.2f));
    i("gear", circle(12, 12, 3) + "M10 3l-.8 3-2.5 1L4 6l-2 4 2 2-.2 2.5L2 17l3 3 2.5-1 2.5 1 1 2h4l1-3 2.5-1 2.5.5 1-4-2-1.5V11l2-2-2-3-3 .5L15 5l-1-2h-4Z");
    i("search", circle(10.8f, 10.8f, 6.8f) + "M16 16l4.2 4.2");
    i("upload", "M12 16V3m-5 5 5-5 5 5M4 15v5a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-5");
    i("cloud", "M7.2 18.5a5.2 5.2 0 1 1 .7-10.3 6 6 0 0 1 11.4 2 4.2 4.2 0 0 1-.5 8.3H7.2Z");
    i("file", "M6 3h8l4 4v14H6V3Zm8 0v5h4M9 12h6m-6 4h6");
    i("heart", "M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1.1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21l8.8-8.6a5.5 5.5 0 0 0 0-7.8Z");
    i("folder", "M3 6a2 2 0 0 1 2-2h5l2 3h7a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6Z");
    i("grid", "M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z");
    i("rack", "M3 20h18M3 11h18M5 11V4.5h3V11M9.5 11V6h3v5M14.5 20v-6h3v6M5.5 20v-5h3v5");
    i("back", "m14.5 5-7 7 7 7");
    i("next", "m9.5 5 7 7-7 7");
    i("check", "m5 12 4.5 4.5L19 7");
    i("panels", "M4 4h7v7H4zM14 4h6v7h-6zM4 14h16v6H4z");
    i("zoomin", circle(10.5f, 10.5f, 6.5f) + "M7.5 10.5h6m-3-3v6m5 2 4 4");
    i("zoomout", circle(10.5f, 10.5f, 6.5f) + "M7.5 10.5h6m2 5 4 4");
    // The ones of the system.
    i("close", "M6 6l12 12M18 6 6 18");
    i("plus", "M12 5v14M5 12h14");
    i("minus", "M5 12h14");
    i("up", "m5 15 7-7 7 7");
    i("down", "m5 9 7 7 7-7");
    i("arrow", "M5 12h13M12.6 6.2 18.4 12l-5.8 5.8");
    i("diag", "M7 17 17 7M9 7h8v8");
    i("more", dot(5.5f) + dot(12) + dot(18.5f));
    i("wifi", "M3 9.5a13 13 0 0 1 18 0M6.2 13a8.4 8.4 0 0 1 11.6 0M9.3 16.4a4 4 0 0 1 5.4 0M12 19.6h.01");
    i("nowifi", "M3 9.5a13 13 0 0 1 4.5-2.8M21 9.5A13 13 0 0 0 11.5 6M6.2 13a8.4 8.4 0 0 1 3.6-2.1M9.3 16.4a4 4 0 0 1 5.4 0M12 19.6h.01M4 4l16 16");
    i("lock", "M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 7 0v3M12 14.5v2.2");
    i("eye", "M2.8 12S6.2 5.9 12 5.9 21.2 12 21.2 12 17.8 18.1 12 18.1 2.8 12 2.8 12ZM12 9.4a2.6 2.6 0 1 0 0 5.2 2.6 2.6 0 0 0 0-5.2Z");
    i("noeye", "M5.2 8.4A15 15 0 0 0 2.8 12s3.4 6.1 9.2 6.1a9 9 0 0 0 3.4-.7M9.6 6.2A9 9 0 0 1 12 5.9c5.8 0 9.2 6.1 9.2 6.1a15 15 0 0 1-2.5 3.2M4 4l16 16");
    i("sun", circle(12, 12, 4.1f) + "M12 2.8v2.4M12 18.8v2.4M2.8 12h2.4M18.8 12h2.4M5.5 5.5l1.7 1.7M16.8 16.8l1.7 1.7M18.5 5.5l-1.7 1.7M7.2 16.8l-1.7 1.7");
    i("moon", "M19.5 14.2A8 8 0 0 1 9.8 4.5a8 8 0 1 0 9.7 9.7Z");
    i("sound", "M4 9.6v4.8h3.4L12 18.4V5.6L7.4 9.6ZM15.4 9a4.3 4.3 0 0 1 0 6M18 6.4a8 8 0 0 1 0 11.2");
    i("mute", "M4 9.6v4.8h3.4L12 18.4V5.6L7.4 9.6ZM16 9.5l5 5M21 9.5l-5 5");
    i("bell", "M6.3 16.5V11a5.7 5.7 0 0 1 11.4 0v5.5l1.5 1.7H4.8ZM10 20.8a2.2 2.2 0 0 0 4 0M12 5.3V3.4");
    i("clock", circle(12, 12, 8.6f) + "M12 7v5.3l3.4 2");
    i("calendar", "M4.5 6h15v14h-15zM4.5 10.3h15M8.5 3.5v4M15.5 3.5v4");
    i("sync", "M4.8 10.2A7.5 7.5 0 0 1 18 7.3l2 2M20 4.8v4.5h-4.5M19.2 13.8A7.5 7.5 0 0 1 6 16.7l-2-2M4 19.2v-4.5h4.5");
    i("card", "M6.5 3h8L19 7.5V21H6.5ZM9.5 6.5v3M12.2 6.5v3M15 8v1.5");
    i("tablet", "M6 3h12a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1ZM10.5 18.2h3");
    i("tool", "M14.5 6.5a4 4 0 0 1 5-1.5l-2.7 2.7.6 1.9 1.9.6L22 7.5a4 4 0 0 1-5.5 4.7L8.3 20.4a2 2 0 0 1-2.8-2.8l8.2-8.2a4 4 0 0 1 .8-2.9Z");
    i("info", circle(12, 12, 8.8f) + "M12 11v5.5M12 7.7h.01");
    i("play", "M8 5.5v13l10.5-6.5Z");
    i("home", "M4 11l8-7 8 7v9h-5.5v-5.5h-5V20H4Z");
    i("trash", "M5 7h14M9.5 7V4.5h5V7M7 7l.8 13h8.4L17 7M10.3 10.5v6M13.7 10.5v6");
    i("edit", "m4.5 19.5 1.2-4.7L16.2 4.3a1.7 1.7 0 0 1 2.4 0l1.1 1.1a1.7 1.7 0 0 1 0 2.4L9.2 18.3ZM14 6.5l3.5 3.5");
    i("camera", "M4 8h3.5l1.5-2.5h6L16.5 8H20v11H4Z" + circle(12, 13.3f, 3.4f));
    i("link", "M9.5 14.5l5-5M11 7l2.3-2.3a4 4 0 0 1 5.7 5.7L16.5 13M13 17l-2.3 2.3A4 4 0 0 1 5 13.6L7.5 11");
    i("book", "M12 6.5C10 5 7 4.5 3.5 4.8V18c3.5-.3 6.5.2 8.5 1.7 2-1.5 5-2 8.5-1.7V4.8C17 4.5 14 5 12 6.5ZM12 6.5v13");
    i("wheel", circle(12, 12, 8.8f) + "M12 3.2v17.6M3.2 12h17.6M5.8 5.8l12.4 12.4M18.2 5.8 5.8 18.2");
    i("speak", "M4 5h16v11H10l-4 4v-4H4Z");
    i("globe", circle(12, 12, 8.8f) + "M3.2 12h17.6M12 3.2c3 2.6 4 5.6 4 8.8s-1 6.2-4 8.8c-3-2.6-4-5.6-4-8.8s1-6.2 4-8.8Z");
    i("rotate", "M8 4h8v16H8zM3 9a9 9 0 0 1 2.5-4.5M21 15a9 9 0 0 1-2.5 4.5");
    i("image", "M4 5h16v14H4ZM4 16l4.5-4.5 3.5 3.5 3-3 5 5" + circle(15.5f, 9.3f, 1.5f));
    i("filter", "M4 6h16M7 12h10M10 18h4");
    i("pad", "M7.5 7.5h9a5 5 0 0 1 4.9 6l-.6 2.9a2.3 2.3 0 0 1-4 1l-1.7-2H8.9l-1.7 2a2.3 2.3 0 0 1-4-1l-.6-2.9a5 5 0 0 1 4.9-6ZM8.2 9.8v3.4M6.5 11.5h3.4M15.2 12.8h.01M17.4 10.6h.01");
    i("ways", "M9.3 3.800h5.400v5.500h5.500v5.400h-5.500v5.500H9.300v-5.500H3.800V9.300h5.500Z");
    i("touch", "M9.8 13.200V7.900a1.600 1.600 0 0 1 3.200 0v4.500l3.900.9a2.100 2.100 0 0 1 1.600 2.500l-.9 4.400H11.200l-4-4.700a1.350 1.350 0 0 1 1.900-1.900ZM6.300 9.600a5.200 5.200 0 1 1 10.200 0");
    i("save", "M12 3.5v10.5M7.5 9.8l4.5 4.5 4.5-4.5M4.5 15.5v4.3h15v-4.3");
    i("load", "M12 14.5V4M7.5 8.4 12 4l4.5 4.4M4.5 15.5v4.3h15v-4.3");
    i("fast", "M4.5 6v12l7.5-6ZM12.5 6v12L20 12Z");
    i("rewind", "M19.5 6v12L12 12ZM11.5 6v12L4 12Z");
    i("erase", "M9 6h11.500v12H9L3.500 12ZM12.200 9.500l4.800 5M17 9.500l-4.800 5");
    i("square", "M5 5h14v14H5Z");
    i("cross", "M5.500 5.500 18.500 18.500M18.500 5.500 5.500 18.500");
    i("circle", circle(12, 12, 7.3f));
    i("triangle", "M12 4.200 20.300 18.600H3.700Z");
    i("leaf", "M6.500 17.500C2.500 10 8 3.500 20.300 4C21 15.500 14.500 21.500 6.500 17.500ZM3.600 20.700C6.500 15 10 11.500 14.800 9.200");
    i("battery", "M2.800 7.500h15.400v9H2.800ZM21.200 10.600v2.800M6 10.600v2.800M9.300 10.600v2.800");
    i("disc", circle(12, 12, 8.8f) + circle(12, 12, 2.6f) + "M12 6a6 6 0 0 1 6 6");
    i("swap", "M4 8h14M14.500 4.500 18 8l-3.500 3.500M20 16H6M9.500 12.500 6 16l3.500 3.500");
    i("again", "M5 12a7 7 0 1 0 2.2-5.1M4.5 4v4.3h4.3");
    i("screen", "M3.5 5h17v11.5h-17ZM8.5 20h7M12 16.5V20");
    i("star", "m12 3.6 2.6 5.3 5.8.8-4.2 4.1 1 5.8L12 16.9l-5.2 2.7 1-5.8L3.6 9.7l5.8-.8Z");
    i("cart", "M6 4h12v13.5h-1.8V20H7.800V17.500H6ZM8.500 7h7v6.500h-7Z");
    i("sort", "M7 5v14M3.5 15.5 7 19l3.5-3.5M13 7h8M13 12h6M13 17h4");
  }

  private static String circle(float x, float y, float r) {
    return "M" + (x - r) + " " + y + "a" + r + " " + r + " 0 1 0 " + 2 * r + " 0a" + r + " " + r + " 0 1 0 " + -2 * r + " 0Z";
  }

  private static String dot(float x) {
    return circle(x, 12, .8f);
  }

  private static final Map<String, Path> paths = new HashMap<>();

  /** An icon, in a square of 24. */
  public static synchronized Path icon(String name) {
    Path p = paths.get(name);
    if (p == null) {
      String d = ICONS.get(name);
      paths.put(name, p = svg(d == null ? circle(12, 12, 8) : d));
    }
    return p;
  }

  public static synchronized void icon(String name, String d) {
    if (ICONS.containsKey(name)) return;
    ICONS.put(name, d);
    paths.remove(name); // Somebody may have asked for it before.
  }

  /** An icon as a picture that goes anywhere. */
  public static final class Glyph extends Drawable {
    private final Path path;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int side;
    private final boolean full;

    public Glyph(String name, int side, int color, float thick, boolean full) {
      path = icon(name);
      this.side = side;
      this.full = full;
      pen.setColor(color);
      pen.setStyle(full ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
      pen.setStrokeWidth(thick);
      pen.setStrokeCap(Paint.Cap.ROUND);
      pen.setStrokeJoin(Paint.Join.ROUND);
      setBounds(0, 0, side, side);
    }

    public void tint(int color) {
      pen.setColor(color);
      invalidateSelf();
    }

    public void draw(Canvas c) {
      Rect b = getBounds();
      float k = Math.min(b.width(), b.height()) / 24f;
      c.save();
      c.translate(b.exactCenterX() - 12 * k, b.exactCenterY() - 12 * k);
      c.scale(k, k);
      c.drawPath(path, pen);
      c.restore();
    }

    public int getIntrinsicWidth() {
      return side;
    }

    public int getIntrinsicHeight() {
      return side;
    }

    public void setAlpha(int a) {
      pen.setAlpha(a);
    }

    public void setColorFilter(ColorFilter f) {
      pen.setColorFilter(f);
    }

    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }

  // ---- Paths written as in SVG ---------------------------------------------------------

  public static Path svg(String d) {
    Path p = new Path();
    int[] at = {0};
    float x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0;
    char op = 'M', last = ' ';
    while (true) {
      skip(d, at);
      if (at[0] >= d.length()) break;
      char ch = d.charAt(at[0]);
      if (Character.isLetter(ch)) {
        op = ch;
        at[0]++;
      } else if (op == 'M') op = 'L';
      else if (op == 'm') op = 'l';
      boolean rel = Character.isLowerCase(op);
      float ox = rel ? x : 0, oy = rel ? y : 0;
      char up = Character.toUpperCase(op);
      switch (up) {
        case 'M':
          x = sx = ox + num(d, at);
          y = sy = oy + num(d, at);
          p.moveTo(x, y);
          break;
        case 'L':
          x = ox + num(d, at);
          y = oy + num(d, at);
          p.lineTo(x, y);
          break;
        case 'H':
          x = ox + num(d, at);
          p.lineTo(x, y);
          break;
        case 'V':
          y = oy + num(d, at);
          p.lineTo(x, y);
          break;
        case 'C':
        case 'S': {
          float x1, y1;
          if (up == 'C') {
            x1 = ox + num(d, at);
            y1 = oy + num(d, at);
          } else {
            boolean smooth = last == 'C' || last == 'S';
            x1 = smooth ? 2 * x - cx : x;
            y1 = smooth ? 2 * y - cy : y;
          }
          cx = ox + num(d, at);
          cy = oy + num(d, at);
          x = ox + num(d, at);
          y = oy + num(d, at);
          p.cubicTo(x1, y1, cx, cy, x, y);
          break;
        }
        case 'Q':
        case 'T': {
          if (up == 'Q') {
            cx = ox + num(d, at);
            cy = oy + num(d, at);
          } else {
            boolean smooth = last == 'Q' || last == 'T';
            cx = smooth ? 2 * x - cx : x;
            cy = smooth ? 2 * y - cy : y;
          }
          x = ox + num(d, at);
          y = oy + num(d, at);
          p.quadTo(cx, cy, x, y);
          break;
        }
        case 'A': {
          float rx = num(d, at), ry = num(d, at), turn = num(d, at);
          boolean large = flag(d, at), sweep = flag(d, at);
          float ex = ox + num(d, at), ey = oy + num(d, at);
          arc(p, x, y, rx, ry, turn, large, sweep, ex, ey);
          x = ex;
          y = ey;
          break;
        }
        case 'Z':
          p.close();
          x = sx;
          y = sy;
          break;
        default:
          return p;
      }
      last = up;
    }
    return p;
  }

  private static void skip(String d, int[] at) {
    while (at[0] < d.length() && (d.charAt(at[0]) == ' ' || d.charAt(at[0]) == ',' || d.charAt(at[0]) == '\n')) at[0]++;
  }

  private static float num(String d, int[] at) {
    skip(d, at);
    int from = at[0], i = from;
    boolean point = false;
    while (i < d.length()) {
      char c = d.charAt(i);
      if (c >= '0' && c <= '9') i++;
      else if (c == '.' && !point) {
        point = true;
        i++;
      } else if ((c == '-' || c == '+') && (i == from || d.charAt(i - 1) == 'e' || d.charAt(i - 1) == 'E')) i++;
      else if ((c == 'e' || c == 'E') && i > from) {
        i++;
        point = true;
      } else break;
    }
    at[0] = i;
    return i == from ? 0 : Float.parseFloat(d.substring(from, i));
  }

  /** The two yes or no of an arc may come stuck together. */
  private static boolean flag(String d, int[] at) {
    skip(d, at);
    return at[0] < d.length() && d.charAt(at[0]++) == '1';
  }

  private static void arc(Path p, double x0, double y0, double rx, double ry, double deg, boolean large, boolean sweep, double x, double y) {
    if (rx == 0 || ry == 0 || x0 == x && y0 == y) {
      p.lineTo((float) x, (float) y);
      return;
    }
    rx = Math.abs(rx);
    ry = Math.abs(ry);
    double f = Math.toRadians(deg), cos = Math.cos(f), sin = Math.sin(f), dx = (x0 - x) / 2, dy = (y0 - y) / 2;
    double x1 = cos * dx + sin * dy, y1 = -sin * dx + cos * dy, l = x1 * x1 / (rx * rx) + y1 * y1 / (ry * ry);
    if (l > 1) {
      rx *= Math.sqrt(l);
      ry *= Math.sqrt(l);
    }
    double a = rx * rx * y1 * y1 + ry * ry * x1 * x1, k = Math.sqrt(Math.max(0, (rx * rx * ry * ry - a) / a)) * (large == sweep ? -1 : 1);
    double c1 = k * rx * y1 / ry, c2 = -k * ry * x1 / rx, mx = cos * c1 - sin * c2 + (x0 + x) / 2, my = sin * c1 + cos * c2 + (y0 + y) / 2;
    double from = Math.atan2((y1 - c2) / ry, (x1 - c1) / rx), turn = Math.atan2((-y1 - c2) / ry, (-x1 - c1) / rx) - from;
    if (sweep && turn < 0) turn += 2 * Math.PI;
    if (!sweep && turn > 0) turn -= 2 * Math.PI;
    int n = (int) Math.ceil(Math.abs(turn) / (Math.PI / 2) - 1e-6);
    double step = turn / n, h = 4 / 3.0 * Math.tan(step / 4);
    for (int i = 0; i < n; i++) {
      double t = from + i * step, u = t + step, ct = Math.cos(t), st = Math.sin(t), cu = Math.cos(u), su = Math.sin(u);
      double ax = rx * (ct - h * st), ay = ry * (st + h * ct), bx = rx * (cu + h * su), by = ry * (su - h * cu), ex = rx * cu, ey = ry * su;
      p.cubicTo(
          (float) (cos * ax - sin * ay + mx), (float) (sin * ax + cos * ay + my),
          (float) (cos * bx - sin * by + mx), (float) (sin * bx + cos * by + my),
          (float) (cos * ex - sin * ey + mx), (float) (sin * ex + cos * ey + my));
    }
  }
}
