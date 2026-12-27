package os.cloudpanels.studio;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;

abstract class Skin extends Activity {
  static final int BG = 0xff091422,
      BAR = 0xff101f31,
      BLOCK = 0xff1a3047,
      DIM = 0xff9eb5cb,
      TXT = 0xfff7f8f4,
      LIME = 0xffc6f65a,
      LINE = 0xff2d455c,
      PEACH = 0xffffa577;
  static final int W = -1, H = -2, C = Gravity.CENTER;
  Typeface bold, normal;
  SharedPreferences pref;
  int width, height;
  float dpi;
  boolean land;
  Toast last;
  final Handler main = new Handler(Looper.getMainLooper());
  final java.util.ArrayList<Pop> openDialogs = new java.util.ArrayList<>();

  void dims() {
    android.util.DisplayMetrics m = getResources().getDisplayMetrics();
    dpi = m.density;
    width = (int) (m.widthPixels / dpi);
    height = (int) (m.heightPixels / dpi);
    land = width > height;
  }

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    pref = getSharedPreferences("prefs", 0);
    dims();
    normal = Typeface.createFromAsset(getAssets(), "regular.ttf");
    bold = Typeface.createFromAsset(getAssets(), "bold.ttf");
    immersive();
  }

  void immersive() {
    getWindow().getDecorView().setSystemUiVisibility(5894);
  }

  public void onWindowFocusChanged(boolean focus) {
    super.onWindowFocusChanged(focus);
    if (focus) immersive();
  }

  int dp(float x) {
    return Math.round(x * dpi);
  }

  int dim(int n) {
    return n > 0 ? dp(n) : n;
  }

  void toast(String msg) {
    if (last != null) last.cancel();
    last = Toast.makeText(this, msg, Toast.LENGTH_SHORT);
    last.show();
  }

  GradientDrawable shape(int color, int radius, int border) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(dp(radius));
    if (border != 0) d.setStroke(dp(1), border);
    return d;
  }

  void bg(View v, int color, int r) {
    v.setBackground(shape(color, r, 0));
  }

  void touch(View v, int fill, int radius, Runnable r) {
    StateListDrawable list = new StateListDrawable();
    list.addState(
        new int[] {android.R.attr.state_pressed},
        shape(fill == LIME ? 0xff95c93b : 0xff33536e, radius, 0));
    list.addState(new int[0], shape(fill, radius, 0));
    v.setBackground(list);
    v.setOnClickListener(z -> r.run());
    v.setFocusable(true);
  }

  LinearLayout box(boolean horizontal) {
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(horizontal ? 0 : 1);
    if (horizontal) root.setGravity(Gravity.CENTER_VERTICAL);
    return root;
  }

  LinearLayout col() {
    return box(false);
  }

  LinearLayout row() {
    return box(true);
  }

  <T extends View> T pad(T v, int x, int y) {
    v.setPadding(dp(x), dp(y), dp(x), dp(y));
    return v;
  }

  <T extends View> T put(LinearLayout par, T child, int w, int h, float weight) {
    par.addView(child, new LinearLayout.LayoutParams(dim(w), dim(h), weight));
    return child;
  }

  <T extends View> T add(LinearLayout p, T v, int w, int h) {
    return put(p, v, w, h, 0);
  }

  void gap(LinearLayout p, int s) {
    boolean row = p.getOrientation() == 0;
    add(p, new Space(this), row ? s : 1, row ? 1 : s);
  }

  void flex(LinearLayout p) {
    put(p, new Space(this), 0, 0, 1);
  }

  TextView label(String str, int size, int color, boolean heavy) {
    TextView v = new TextView(this);
    v.setTypeface(heavy ? bold : normal);
    v.setText(str);
    v.setTextColor(color);
    v.setTextSize(size);
    v.setGravity(Gravity.CENTER_VERTICAL);
    v.setIncludeFontPadding(false);
    return v;
  }

  TextView one(String str, int size, int color, boolean heavy) {
    TextView v = label(str, size, color, heavy);
    v.setSingleLine();
    v.setEllipsize(TextUtils.TruncateAt.END);
    return v;
  }

  TextView btn(String text, int color, Runnable r) {
    TextView v = pad(one(text, 15, color == LIME ? BG : TXT, true), 12, 0);
    v.setGravity(C);
    touch(v, color, 11, r);
    return v;
  }

  void pair(LinearLayout c, String first, Runnable r1, String second, Runnable r2) {
    LinearLayout b = add(c, row(), W, 48);
    put(b, btn(first, BLOCK, r1), 0, W, 1);
    gap(b, 8);
    put(b, btn(second, LIME, r2), 0, W, 1);
  }

  class Pop {
    Dialog dlg;
    LinearLayout body, head;

    Pop(String title) {
      dlg = new Dialog(Skin.this, android.R.style.Theme_Holo_Dialog_NoActionBar_MinWidth);
      dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
      LinearLayout outer = pad(col(), 16, 12);
      outer.setBackground(shape(BAR, 19, LINE));
      head = add(outer, row(), W, 46);
      put(head, one(title, 20, TXT, true), 0, W, 1);
      add(head, ic("close", "Fechar", this::close), 44, 44);
      gap(outer, 6);
      ScrollView scroll = new ScrollView(Skin.this);
      body = pad(col(), 1, 3);
      scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
      put(outer, scroll, W, H, 1);
      dlg.setContentView(outer);
      Window w = dlg.getWindow();
      w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
      w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
      w.setDimAmount(.64f);
      dlg.setCanceledOnTouchOutside(true);
    }

    void show() {
      if (isFinishing()) return;
      dlg.setOnDismissListener(d -> openDialogs.remove(this));
      dlg.show();
      openDialogs.add(this);
      fitWindow();
    }

    void fitWindow() {
      int w = dp(Math.min(width - 24, 486)), h = dp(height - 28);
      View root = dlg.findViewById(android.R.id.content);
      root.measure(
          View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
          View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST));
      dlg.getWindow().setLayout(w, Math.min(h, root.getMeasuredHeight() + dp(5)));
    }

    void close() {
      dlg.dismiss();
    }

    TextView note(String s) {
      return add(body, pad(label(s, 15, DIM, false), 4, 7), W, H);
    }

    TextView action(String text, Runnable act) {
      gap(body, 6);
      return add(
          body,
          btn(
              text,
              BLOCK,
              () -> {
                close();
                act.run();
              }),
          W,
          48);
    }

    EditText input(String initial, int max) {
      EditText v = new EditText(Skin.this);
      v.setText(initial);
      v.setSingleLine();
      v.setTextColor(TXT);
      v.setTypeface(normal);
      v.setTextSize(17);
      v.setFilters(new InputFilter[] {new InputFilter.LengthFilter(max)});
      v.selectAll();
      bg(v, BLOCK, 10);
      pad(v, 13, 0);
      add(body, v, W, 50);
      return v;
    }
  }

  interface Words {
    void set(String value);
  }

  void ask(String title, String initial, Words ok) {
    Pop p = new Pop(title);
    EditText v = p.input(initial, 40);
    gap(p.body, 14);
    Runnable confirm =
        () -> {
          String name = v.getText().toString().trim();
          if (name.length() == 0) {
            v.setError("Digite um nome");
            return;
          }
          p.close();
          ok.set(name);
        };
    pair(p.body, "Cancelar", p::close, "Salvar", confirm);
    v.setOnEditorActionListener(
        (t, i, e) -> {
          confirm.run();
          return true;
        });
    p.show();
  }

  void confirm(String heading, String msg, String go, Runnable yes) {
    Pop p = new Pop(heading);
    p.note(msg);
    gap(p.body, 12);
    pair(
        p.body,
        "Cancelar",
        p::close,
        go,
        () -> {
          p.close();
          yes.run();
        });
    p.show();
  }

  static String design(String s) {
    switch (s) {
      case "back":
        return "M15 5 L8 12 L15 19";
      case "close":
        return "M6 6 L18 18 M18 6 L6 18";
      case "plus":
        return "M12 4 L12 20 M4 12 L20 12";
      case "undo":
        return "M8 4 L3 9 L8 14 M4 9 L14 9 C23 9 23 20 14 20 L9 20";
      case "redo":
        return "M16 4 L21 9 L16 14 M20 9 L10 9 C1 9 1 20 10 20 L15 20";
      case "gear":
        return "M10 3 L14 3 L15 5 L17 6 L20 6 L22 10 L20 12 L20 14 L21 16 L18 20 L15 19 L13 22 L10"
            + " 22 L9 19 L6 18 L4 18 L2 14 L4 12 L4 10 L3 8 L6 5 L8 6 Z O12 12 3.5";
      case "phone":
        return "M7 2 L17 2 Q19 2 19 4 L19 20 Q19 22 17 22 L7 22 Q5 22 5 20 L5 4 Q5 2 7 2 Z"
            + " M10 18.5 L14 18.5 M8 9 Q12 5.5 16 9 M10 12 Q12 10 14 12";
      case "library":
        return "M3 4 L7 4 L7 20 L3 20 Z M7 6 L11 6 L11 20 L7 20 Z M13 5 L17 4 L21 19 L17 20 Z"
            + " M3 15 L7 15 M16 15 L20 14";
      case "link":
        return "M9 15 L15 9 M13 6 L15 4 Q18 1 21 4 Q24 7 21 10 L17 14 Q14 17 11 14"
            + " M11 18 L9 20 Q6 23 3 20 Q0 17 3 14 L7 10 Q10 7 13 10";
      case "pen":
        return "M5 13 L16 2 L22 8 L11 19 L2 22 Z M14 5 L19 10 M5 13 L11 19 M3 18 L6 21";
      case "eraser":
        return "M3 12 L13 2 L22 11 L12 21 L9 21 L3 15 Z M7 8 L16 17 M12 21 L22 21";
      case "fill":
        return "M2 12 L11 3 L20 12 L11 21 Z M6 2 L12 10 M3 12 L19 12 M20 16 Q15 22 20 22 Q24 22 20"
            + " 16";
      case "drop":
        return "M3 21 L5 16 L14 7 L17 10 L8 19 Z M11 5 L19 13 M14 7 L18 3 C21 0 24 3 21 6 L17 10";
      case "layers":
        return "M2 8 L12 3 L22 8 L12 13 Z M2 12 L12 17 L22 12 M2 16 L12 21 L22 16";
      case "shapes":
        return "M13 10 L13 3 L3 3 L3 13 L9 13 O15.5 15.5 6.2";
      case "download":
        return "M12 3 L12 15 M7 10 L12 15 L17 10 M3 16 L3 21 L21 21 L21 16";
      case "more":
        return "O4 12 1.3 O12 12 1.3 O20 12 1.3";
      case "up":
        return "M5 15 L12 8 L19 15";
      case "down":
        return "M5 9 L12 16 L19 9";
      case "eye":
        return "M2 12 Q12 -3 22 12 Q12 27 2 12 O12 12 3.5";
      case "hidden":
        return "M3 3 L21 21 M4 9 L2 12 Q8 20 14 18 M9 6 Q17 4 22 12 L20 15";
      case "arrow":
        return "M4 12 L20 12 M13 5 L20 12 L13 19";
      case "expand":
        return "M8 3 L3 3 L3 8 M16 3 L21 3 L21 8 M3 16 L3 21 L8 21 M16 21 L21 21 L21 16";
      default:
        return "O12 12 9";
    }
  }

  static Path glyph(String key) {
    Path path = new Path();
    String[] a = design(key).split(" ");
    int j = 0;
    while (j < a.length) {
      String t = a[j++];
      char c = t.charAt(0);
      if (c == 'Z') {
        path.close();
        continue;
      }
      float x = Float.parseFloat(t.substring(1)), y = Float.parseFloat(a[j++]);
      if (c == 'M') path.moveTo(x, y);
      if (c == 'L') path.lineTo(x, y);
      if (c == 'O') path.addCircle(x, y, Float.parseFloat(a[j++]), Path.Direction.CW);
      if (c == 'Q') path.quadTo(x, y, Float.parseFloat(a[j++]), Float.parseFloat(a[j++]));
      if (c == 'C')
        path.cubicTo(
            x,
            y,
            Float.parseFloat(a[j++]),
            Float.parseFloat(a[j++]),
            Float.parseFloat(a[j++]),
            Float.parseFloat(a[j++]));
    }
    return path;
  }

  class Icon extends View {
    String id;
    Path path;
    int tint = TXT, val;
    float side = 24;
    boolean active;
    Paint p = new Paint(3);

    Icon(String cmd, String text, Runnable r) {
      super(Skin.this);
      id = cmd;
      path = glyph(cmd);
      setContentDescription(text);
      touch(this, 0, 12, r);
      setOnLongClickListener(
          v -> {
            toast(getContentDescription().toString());
            return true;
          });
    }

    protected void onDraw(Canvas c) {
      int h = getHeight(), w = getWidth();
      float d = Math.min(Math.min(h - 4, w - 4), dp(50));
      float s = Math.min(dp(side), d * .7f);
      c.translate(w * .5f, h * .5f);
      p.setStyle(Paint.Style.FILL);
      if (active) {
        p.setColor(LIME);
        c.drawRoundRect(new RectF(-d / 2, -d / 2, d / 2, d / 2), dp(13), dp(13), p);
      }
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      p.setColor(!isEnabled() ? 0xff52677f : active ? BG : tint);
      c.scale(s / 24, s / 24);
      c.translate(-12, -12);
      p.setStrokeWidth(1.85f);
      if (id.equals("color")) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xffffffff);
        c.drawCircle(12, 12, 12, p);
        p.setColor(val);
        c.drawCircle(12, 12, 10, p);
      } else c.drawPath(path, p);
    }
  }

  Icon ic(String key, String name, Runnable click) {
    return new Icon(key, name, click);
  }

  interface Slide {
    void set(int v, boolean done);
  }

  class Bar extends View {
    int min, max, value;
    Slide callback;
    Paint p = new Paint(3);
    int color = LIME;

    Bar(String name, int lo, int hi, int initial, Slide r) {
      super(Skin.this);
      min = lo;
      max = hi;
      callback = r;
      value = initial;
      setContentDescription(name);
    }

    protected void onDraw(Canvas c) {
      float x = dp(10), y = getHeight() / 2f, w = getWidth() - 2 * x;
      float k = x + w * (value - min) / (max - min);
      p.setStrokeWidth(dp(4));
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setColor(0xff41576e);
      c.drawLine(x, y, x + w, y, p);
      p.setColor(color);
      c.drawLine(x, y, k, y, p);
      c.drawCircle(k, y, dp(8), p);
      p.setColor(BAR);
      c.drawCircle(k, y, dp(3), p);
    }

    public boolean onTouchEvent(MotionEvent e) {
      if (!isEnabled()) return false;
      int a = e.getActionMasked();
      boolean end = a == 1 || a == 3;
      getParent().requestDisallowInterceptTouchEvent(!end);
      if (a != 3)
        value =
            Math.max(
                min,
                Math.min(
                    max,
                    Math.round(min + (max - min) * (e.getX() - dp(10)) / (getWidth() - dp(20f)))));
      invalidate();
      callback.set(value, end);
      return true;
    }
  }
}
