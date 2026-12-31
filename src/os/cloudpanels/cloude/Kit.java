package os.cloudpanels.cloude;

import android.app.*;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.util.DisplayMetrics;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;

/** The pieces every screen of CLOUDE OS is made of. */
public final class Kit {
  public static final int MAIN = 0, SECOND = 1, GHOST = 2, DANGER = 3;
  public static final int FILL = -1, WRAP = -2;
  public final Activity a;
  public final float density;
  public final Typeface regular, medium, semi, title;
  public final List<Sheet> open = new ArrayList<>();
  /** What the lime is on this screen: warm where one draws, blue where one writes. */
  public int accent = Ink.LIME;

  public Kit(Activity a) {
    this.a = a;
    density = a.getResources().getDisplayMetrics().density;
    regular = Ink.text(a);
    medium = Ink.medium(a);
    semi = Ink.semi(a);
    title = Ink.title(a);
  }

  // ---- The window -----------------------------------------------------------------

  /** The whole screen, without Android's bars and without the lock that asks to slide. */
  public static void whole(Activity a) {
    Window w = a.getWindow();
    // With the lock of the app, the one of Android does not even show for a moment.
    w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD | (Gate.on() ? WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED : 0));
    w.getDecorView().setSystemUiVisibility(5894);
  }

  /**
   * When an app takes the whole screen, Android does not make room for its keyboard: it pushes the
   * screen up. This makes the room, before anything is drawn, so that nothing has to be pushed.
   */
  public static void room(Activity a) {
    View all = a.findViewById(android.R.id.content);
    Rect r = new Rect();
    all.getViewTreeObserver().addOnPreDrawListener(() -> {
      if (all.getPaddingBottom() == 0 && !(a.getCurrentFocus() instanceof EditText)) return true;
      all.getWindowVisibleDisplayFrame(r);
      int h = all.getRootView().getHeight(), under = h - r.bottom;
      if (under < h / 6) under = 0;
      if (all.getPaddingBottom() == under) return true;
      all.setPadding(0, 0, 0, under);
      return false; // Not yet: first everything takes its new place.
    });
  }

  public int width() {
    DisplayMetrics m = a.getResources().getDisplayMetrics();
    return (int) (m.widthPixels / m.density);
  }

  public int height() {
    DisplayMetrics m = a.getResources().getDisplayMetrics();
    return (int) (m.heightPixels / m.density);
  }

  public boolean land() {
    return width() > height();
  }

  public int dp(float n) {
    return Math.round(n * density);
  }

  // ---- Putting things in place --------------------------------------------------------

  public LinearLayout col() {
    LinearLayout l = new LinearLayout(a);
    l.setOrientation(LinearLayout.VERTICAL);
    return l;
  }

  public LinearLayout row() {
    LinearLayout l = new LinearLayout(a);
    l.setGravity(Gravity.CENTER_VERTICAL);
    return l;
  }

  private int side(int n) {
    return n > 0 ? dp(n) : n;
  }

  public <T extends View> T add(LinearLayout p, T v, int w, int h, float weight) {
    p.addView(v, new LinearLayout.LayoutParams(side(w), side(h), weight));
    return v;
  }

  public <T extends View> T add(LinearLayout p, T v, int w, int h) {
    return add(p, v, w, h, 0);
  }

  public <T extends View> T put(LinearLayout p, T v) {
    return add(p, v, FILL, WRAP, 0);
  }

  public void gap(LinearLayout p, int n) {
    boolean flat = p.getOrientation() == LinearLayout.HORIZONTAL;
    add(p, new Space(a), flat ? n : 1, flat ? 1 : n, 0);
  }

  public void push(LinearLayout p) {
    add(p, new Space(a), 0, 0, 1);
  }

  public <T extends View> T pad(T v, float left, float top, float right, float bottom) {
    v.setPadding(dp(left), dp(top), dp(right), dp(bottom));
    return v;
  }

  public <T extends View> T pad(T v, float x, float y) {
    return pad(v, x, y, x, y);
  }

  public View rule(LinearLayout p) {
    View v = new View(a);
    v.setBackgroundColor(Ink.FAINT);
    p.addView(v, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
    return v;
  }

  // ---- Words ------------------------------------------------------------------------

  /**
   * Some letters, such as the r and the y, are drawn a little past their own room, and Android cuts what passes the edge: this
   * one has a little more. And the name of a button gets smaller before it is cut: each language has it in its own size.
   */
  private static final class Words extends TextView {
    private final int more;
    /** The size it was given, for the ones that may get smaller; and in how many lines they may be. */
    private float full;
    private int lines;
    private boolean mine;

    Words(Context c, float density) {
      super(c);
      more = Math.max(3, Math.round(2 * density));
    }

    /** The signs that no letter of Android 4.4 has, such as the two arrows of going back, are drawn here. */
    public void setText(CharSequence s, BufferType type) {
      super.setText(signs(s), type);
    }

    void fit(int most) {
      full = getTextSize();
      lines = most;
    }

    public void setTextSize(int unit, float size) {
      super.setTextSize(unit, size);
      if (full > 0 && !mine) full = getTextSize();
    }

    protected void onTextChanged(CharSequence s, int start, int before, int after) {
      super.onTextChanged(s, start, before, after);
      if (full > 0) requestLayout();
    }

    protected void onMeasure(int w, int h) {
      int how = MeasureSpec.getMode(w);
      boolean tall = MeasureSpec.getMode(h) == MeasureSpec.EXACTLY;
      if (full > 0 && (lines == 1 ? how != MeasureSpec.UNSPECIFIED : how == MeasureSpec.EXACTLY && tall)) {
        float room = MeasureSpec.getSize(w) - getCompoundPaddingLeft() - getCompoundPaddingRight() - 1.5f, now = getTextSize();
        float all = getPaint().measureText(getText().toString()) * full / now, size = full;
        if (all > room && room > 0) {
          size = Math.max(full * .8f, full * room / all);
          // Still too long for one line: two small ones.
          if (lines > 1 && size * all > full * room * 1.01f) size = Math.min(size, (MeasureSpec.getSize(h) - getCompoundPaddingTop() - getCompoundPaddingBottom()) / 2.46f);
        }
        if (Math.abs(size - now) > .1f) {
          mine = true;
          setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
          mine = false;
        }
      }
      super.onMeasure(w, h);
      if (how == MeasureSpec.EXACTLY) return;
      int wide = getMeasuredWidth() + more;
      setMeasuredDimension(how == MeasureSpec.AT_MOST ? Math.min(wide, MeasureSpec.getSize(w)) : wide, getMeasuredHeight());
    }
  }

  /** Each sign inside a text, and the drawing that takes its place. */
  private static final String SIGNS = "\u23ea\u23e9\ue010\u25a1\u2715\u25cb\u25b3";
  private static final String[] DRAWN = {"rewind", "fast", "play", "square", "cross", "circle", "triangle"};

  static CharSequence signs(CharSequence s) {
    android.text.SpannableString o = null;
    for (int i = 0; s != null && i < s.length(); i++) {
      int at = SIGNS.indexOf(s.charAt(i));
      if (at < 0) continue;
      if (o == null) o = new android.text.SpannableString(s);
      o.setSpan(new Sign(DRAWN[at]), i, i + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
    return o == null ? s : o;
  }

  private static final class Sign extends android.text.style.ReplacementSpan {
    private final String icon;
    private Ink.Glyph g;
    private int side;

    Sign(String icon) {
      this.icon = icon;
    }

    public int getSize(Paint p, CharSequence s, int from, int to, Paint.FontMetricsInt m) {
      if (m != null) p.getFontMetricsInt(m);
      return Math.round(p.getTextSize() * 1.3f);
    }

    public void draw(Canvas c, CharSequence s, int from, int to, float x, int top, int y, int bottom, Paint p) {
      int n = Math.round(p.getTextSize() * 1.3f);
      if (g == null || side != n) g = new Ink.Glyph(icon, side = n, p.getColor(), 2f, false);
      g.tint(p.getColor());
      c.save();
      c.translate(x, y - n * .78f);
      g.draw(c);
      c.restore();
    }
  }

  private TextView words(CharSequence s, float size, int color, Typeface face) {
    TextView v = new Words(a, density);
    v.setTypeface(face);
    v.setText(s);
    v.setTextSize(size);
    v.setTextColor(color);
    v.setIncludeFontPadding(false);
    v.setLineSpacing(0, 1.22f);
    v.setGravity(Gravity.CENTER_VERTICAL);
    return v;
  }

  public TextView text(CharSequence s, float size, int color) {
    return words(s, size, color, regular);
  }

  public TextView strong(CharSequence s, float size, int color) {
    return words(s, size, color, semi);
  }

  public TextView title(CharSequence s, float size) {
    TextView v = words(s, size, Ink.TEXT, title);
    v.setLineSpacing(0, 1.08f);
    return v;
  }

  /** The small line in capitals above a title. */
  public TextView eyebrow(String s) {
    return words(spaced(s.toUpperCase(T.locale)), 10.5f, Ink.DIM, semi);
  }

  /** Letters a little apart, which Android 4.4 does not know how to do by itself. */
  public static CharSequence spaced(String s) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      b.append(s.charAt(i));
      if (i < s.length() - 1) b.append('\u200a');
    }
    return b;
  }

  public TextView one(TextView v) {
    v.setSingleLine();
    v.setEllipsize(TextUtils.TruncateAt.END);
    return v;
  }

  /** One line, in smaller letters when it does not fit: for the names of the buttons, which each language has in its size. */
  public TextView fit(TextView v) {
    one(v);
    if (v instanceof Words) ((Words) v).fit(1);
    return v;
  }

  public TextView most(TextView v, int lines) {
    v.setMaxLines(lines);
    v.setEllipsize(TextUtils.TruncateAt.END);
    return v;
  }

  // ---- Buttons ------------------------------------------------------------------------

  public Ink.Glyph glyph(String icon, int side, int color) {
    return new Ink.Glyph(icon, dp(side), color, 1.7f, false);
  }

  public void act(View v, Runnable r) {
    v.setClickable(true);
    v.setFocusable(true);
    v.setOnClickListener(
        x -> {
          x.playSoundEffect(SoundEffectConstants.CLICK);
          r.run();
        });
  }

  public void hold(View v, Runnable r) {
    v.setLongClickable(true);
    v.setOnLongClickListener(
        x -> {
          r.run();
          return true;
        });
  }

  public TextView button(String s, int style, Runnable r) {
    return button(s, null, style, r);
  }

  public TextView button(String s, String icon, int style, Runnable r) {
    int ink = style == MAIN ? Ink.ONLIME : style == DANGER ? Ink.RED : Ink.TEXT;
    TextView v = words(s, 14.5f, ink, semi);
    ((Words) v).fit(2);
    v.setGravity(Gravity.CENTER);
    v.setMaxLines(2);
    v.setMinHeight(dp(46));
    pad(v, 17, 9);
    v.setBackground(
        Ink.touch(
            density,
            style == MAIN ? accent : style == GHOST ? 0 : Ink.RAISED,
            10,
            style == MAIN || style == GHOST ? 0 : style == DANGER ? 0x55ff919d : 0xff38465a));
    if (icon != null) {
      v.setCompoundDrawables(glyph(icon, 19, ink), null, null, null);
      v.setCompoundDrawablePadding(dp(9));
      v.setGravity(Gravity.CENTER_VERTICAL);
    }
    act(v, r);
    return v;
  }

  /** The same, with the icon beside the word, both in the middle: for a wide one. */
  public TextView middle(String s, String icon, int style, Runnable r) {
    TextView v = button(SIGNS.charAt(Arrays.asList(DRAWN).indexOf(icon)) + "  " + s, style, r);
    v.setContentDescription(s);
    return v;
  }

  /** A button with nothing but an icon. */
  public ImageView icon(String icon, String name, Runnable r) {
    return icon(icon, name, 22, Ink.TEXT, 0, r);
  }

  public ImageView icon(String icon, String name, int side, int color, int fill, Runnable r) {
    ImageView v = new ImageView(a);
    v.setScaleType(ImageView.ScaleType.CENTER);
    v.setImageDrawable(glyph(icon, side, color));
    v.setContentDescription(name);
    v.setBackground(Ink.touch(density, fill, 12, 0));
    if (r != null) act(v, r);
    return v;
  }

  public TextView chip(String s, boolean on, Runnable r) {
    TextView v = words(s, 13.5f, on ? accent : Ink.MUTED, medium);
    v.setGravity(Gravity.CENTER);
    v.setSingleLine();
    pad(v, 13, 0);
    v.setMinHeight(dp(38));
    v.setBackground(Ink.touch(density, on ? Ink.alpha(accent, .12f) : 0x00101010, 8, on ? Ink.alpha(accent, .34f) : 0xff38465a));
    act(v, r);
    return v;
  }

  /** One choice out of a few, side by side. */
  public LinearLayout tabs(String[] names, String[] icons, int on, Pick pick) {
    LinearLayout l = row();
    pad(l, 4, 4);
    l.setBackground(Ink.box(density, 0xff0a111b, 11, 0xff2c394b));
    for (int i = 0; i < names.length; i++) {
      int n = i;
      boolean yes = i == on;
      TextView v = words(names[i], 13.5f, yes ? accent : Ink.MUTED, medium);
      v.setSingleLine();
      v.setGravity(Gravity.CENTER);
      pad(v, 12, 0);
      v.setMinHeight(dp(38));
      v.setBackground(Ink.touch(density, yes ? Ink.alpha(accent, .13f) : 0x00101010, 7, yes ? Ink.alpha(accent, .3f) : 0));
      if (icons != null && icons[i] != null) {
        v.setCompoundDrawables(glyph(icons[i], 16, yes ? accent : Ink.MUTED), null, null, null);
        v.setCompoundDrawablePadding(dp(6));
      }
      act(v, () -> pick.at(n));
      add(l, v, WRAP, WRAP);
      if (i < names.length - 1) gap(l, 4);
    }
    return l;
  }

  public interface Pick {
    void at(int n);
  }

  /** A choice that opens a list. */
  public TextView select(String s, Runnable r) {
    TextView v = words(s, 13.5f, Ink.TEXT, medium);
    v.setSingleLine();
    v.setEllipsize(TextUtils.TruncateAt.END);
    v.setMaxWidth(dp(190));
    pad(v, 12, 0, 9, 0);
    v.setMinHeight(dp(40));
    v.setCompoundDrawables(null, null, glyph("down", 14, Ink.MUTED), null);
    v.setCompoundDrawablePadding(dp(7));
    v.setBackground(Ink.touch(density, Ink.DEEP, 9, 0xff303d50));
    act(v, r);
    return v;
  }

  public LinearLayout card() {
    LinearLayout l = col();
    pad(l, 18, 16);
    l.setBackground(Ink.box(density, Ink.SURFACE, 14, Ink.LINE));
    return l;
  }

  /** A line of settings: what it is, a word about it, and what changes it. */
  public LinearLayout setting(LinearLayout card, String icon, String name, String about, View control) {
    if (card.getChildCount() > 0) {
      gap(card, 13);
      rule(card);
      gap(card, 13);
    }
    LinearLayout r = row();
    r.setMinimumHeight(dp(44));
    if (icon != null) {
      ImageView v = new ImageView(a);
      v.setScaleType(ImageView.ScaleType.CENTER);
      v.setImageDrawable(glyph(icon, 21, accent));
      v.setBackground(Ink.box(density, Ink.alpha(accent, .1f), 10, 0));
      add(r, v, 40, 40);
      gap(r, 14);
    }
    LinearLayout copy = col();
    put(copy, strong(name, 15.5f, Ink.TEXT));
    if (about != null && !about.isEmpty()) {
      gap(copy, 3);
      put(copy, text(about, 13, Ink.MUTED));
    }
    add(r, copy, 0, WRAP, 1);
    if (control != null) {
      gap(r, 14);
      LinearLayout.LayoutParams at = control.getLayoutParams() instanceof LinearLayout.LayoutParams
          ? (LinearLayout.LayoutParams) control.getLayoutParams()
          : new LinearLayout.LayoutParams(-2, -2);
      r.addView(control, at);
      // The name of a switch turns it too.
      if (control instanceof Flip) r.setOnClickListener(x -> control.performClick());
    }
    put(card, r);
    return r;
  }

  /** The same, for a line that is itself the button. */
  public LinearLayout line(LinearLayout card, String icon, String name, String about, Runnable r) {
    ImageView go = new ImageView(a);
    go.setScaleType(ImageView.ScaleType.CENTER);
    go.setImageDrawable(glyph("next", 18, Ink.DIM));
    go.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(40)));
    LinearLayout l = setting(card, icon, name, about, go);
    l.setContentDescription(name);
    l.setBackground(Ink.touch(density, 0x00101010, 10, 0));
    act(l, r);
    return l;
  }

  private static final class Line {
    LinearLayout row;
    TextView name, about;
    Runnable go;
  }

  /** The same line for a list of many. old: one that is not on the screen any more, which now speaks of this. */
  public View line(View old, String icon, String name, String about, Runnable r) {
    if (old == null) {
      final Line l = new Line();
      LinearLayout c = pad(col(), 0, 6);
      l.row = line(c, icon, name, about, () -> l.go.run());
      LinearLayout copy = (LinearLayout) l.row.getChildAt(2);
      l.name = (TextView) copy.getChildAt(0);
      if (about != null) l.about = (TextView) copy.getChildAt(2);
      c.setTag(l);
      old = c;
    }
    Line l = (Line) old.getTag();
    l.name.setText(name);
    if (l.about != null) l.about.setText(about);
    l.row.setContentDescription(name);
    l.go = r;
    return old;
  }

  // ---- Yes or no ----------------------------------------------------------------------

  public interface Turned {
    void to(boolean yes);
  }

  public Flip flip(String name, boolean on, Turned t) {
    return new Flip(this, name, on, t);
  }

  public static final class Flip extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Kit k;
    private boolean on;

    Flip(Kit k, String name, boolean on, Turned t) {
      super(k.a);
      this.k = k;
      this.on = on;
      setLayoutParams(new LinearLayout.LayoutParams(k.dp(52), k.dp(44)));
      say(name);
      k.act(
          this,
          () -> {
            this.on = !this.on;
            say(name);
            invalidate();
            t.to(this.on);
          });
    }

    private void say(String name) {
      setContentDescription(name + ": " + (on ? T.s("on") : T.s("off")));
    }

    public void set(boolean yes) {
      on = yes;
      invalidate();
    }

    protected void onDraw(Canvas c) {
      float w = k.dp(46), h = k.dp(27), x = (getWidth() - w) / 2, y = (getHeight() - h) / 2, u = k.dp(3);
      r.set(x, y, x + w, y + h);
      p.setColor(on ? k.accent : 0xff344254);
      c.drawRoundRect(r, h / 2, h / 2, p);
      p.setColor(on ? Ink.ONLIME : 0xffd6dee8);
      c.drawCircle(on ? x + w - h / 2 : x + h / 2, y + h / 2, h / 2 - u, p);
    }
  }

  // ---- More or less -------------------------------------------------------------------

  public interface Slid {
    void to(int value, boolean done);
  }

  public Slider slider(String name, int from, int to, int now, Slid s) {
    return new Slider(this, name, from, to, now, s);
  }

  public static final class Slider extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Kit k;
    private final Slid slid;
    public final int from;
    public int to, now;

    Slider(Kit k, String name, int from, int to, int now, Slid s) {
      super(k.a);
      this.k = k;
      this.from = from;
      this.to = to;
      this.now = now;
      slid = s;
      setContentDescription(name);
    }

    /** Who writes its number down. */
    public Slid shown;

    public void set(int v) {
      now = Math.max(from, Math.min(to, v));
      if (shown != null) shown.to(now, false);
      invalidate();
    }

    /** How far it goes. */
    public void span(int most) {
      to = most;
      set(now);
    }

    /** Moved by something else: whoever listens hears it too. */
    public void tell(boolean done) {
      slid.to(now, done);
    }

    protected void onMeasure(int w, int h) {
      setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getMode(h) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(h) : k.dp(44));
    }

    protected void onDraw(Canvas c) {
      float e = k.dp(12), w = getWidth() - 2 * e, y = getHeight() / 2f, u = k.dp(3);
      float at = e + w * (now - from) / Math.max(1, to - from);
      p.setColor(0xff344254);
      r.set(e, y - u, e + w, y + u);
      c.drawRoundRect(r, u, u, p);
      p.setColor(isEnabled() ? k.accent : 0xff58677a);
      r.right = at;
      c.drawRoundRect(r, u, u, p);
      p.setColor(isEnabled() ? 0xffffffff : 0xff8fa0b3);
      c.drawCircle(at, y, k.dp(11), p);
    }

    private float x0, y0;
    private boolean held;

    public boolean onTouchEvent(MotionEvent e) {
      if (!isEnabled()) return false;
      int what = e.getActionMasked();
      boolean up = what == MotionEvent.ACTION_UP, done = up || what == MotionEvent.ACTION_CANCEL;
      if (what == MotionEvent.ACTION_DOWN) {
        x0 = e.getX();
        y0 = e.getY();
        held = !rolls();
      } else if (!held && !done) held = Math.abs(e.getX() - x0) > Math.max(k.dp(8), Math.abs(e.getY() - y0));
      // On a page that rolls, a finger that goes up or down only passes by: it takes the page along, and changes nothing here.
      if (!held && !up) return true;
      getParent().requestDisallowInterceptTouchEvent(!done);
      if (what != MotionEvent.ACTION_CANCEL) {
        float edge = k.dp(12);
        set(Math.round(from + (to - from) * (e.getX() - edge) / (getWidth() - 2 * edge)));
      }
      slid.to(now, done);
      return true;
    }

    private boolean rolls() {
      for (ViewParent v = getParent(); v != null; v = v.getParent()) if (v instanceof ScrollView || v instanceof AbsListView) return true;
      return false;
    }
  }

  // ---- Writing with the keyboard --------------------------------------------------------

  public EditText field(String hint, String value, int kind, int most) {
    EditText v = new EditText(a);
    v.setInputType(kind);
    v.setTypeface(regular);
    v.setText(value);
    v.setHint(hint);
    v.setHintTextColor(0xff6f7e92);
    v.setTextColor(Ink.TEXT);
    v.setTextSize(16);
    v.setFilters(new InputFilter[] {new InputFilter.LengthFilter(most)});
    pad(v, 14, 11);
    v.setMinHeight(dp(50));
    v.setBackground(Ink.box(density, 0xff0a111b, 10, 0xff33414f));
    if (value.length() > 0 && (kind & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0) v.setSelection(value.length());
    return v;
  }

  public EditText field(String hint, String value) {
    return field(hint, value, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 120);
  }

  /** What is typed here is not shown, nor kept by Android. */
  public EditText secret(String hint) {
    EditText v = field(hint, "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 256);
    v.setSaveEnabled(false);
    v.setTypeface(regular);
    return v;
  }

  public void keyboard(EditText v) {
    v.requestFocus();
    v.postDelayed(() -> ((InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(v, 0), 120);
  }

  public void enter(EditText v, Runnable r) {
    v.setOnEditorActionListener(
        (t, i, e) -> {
          // When the key comes up: at the way down, whoever got the focus would take the rest of it, and pass it on.
          if (e == null || e.getAction() == KeyEvent.ACTION_UP) r.run();
          return true;
        });
  }

  // ---- What opens over the screen -------------------------------------------------------

  public Sheet sheet(String title) {
    return new Sheet(title);
  }

  public interface Rows {
    /** old: one that is not on the screen any more, to be used again if it helps. */
    View row(int i, View old);
  }

  public interface Many {
    int many();
  }

  public final class Sheet {
    public final Dialog dialog;
    public final LinearLayout body;
    public Runnable onClose;
    private final LinearLayout outer;
    private final ScrollView scroll;
    private ListView many;
    private TextView named;
    private int widest = 520;

    Sheet(String name) {
      dialog = new Dialog(a, android.R.style.Theme_Holo_Dialog_NoActionBar_MinWidth);
      dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
      outer = col();
      outer.setBackground(Ink.box(density, Ink.SURFACE, 18, 0xff35445a));
      if (name != null) {
        LinearLayout head = pad(row(), 20, 12, 10, 4);
        add(head, named = most(title(name, 21), 2), 0, WRAP, 1);
        gap(head, 8);
        add(head, icon("close", T.s("Close"), 20, Ink.MUTED, 0, this::close), 46, 46);
        put(outer, head);
      }
      scroll = new ScrollView(a);
      scroll.setVerticalFadingEdgeEnabled(false);
      body = pad(col(), 20, name == null ? 18 : 4, 20, 20);
      scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
      add(outer, scroll, FILL, WRAP, 1);
      dialog.setContentView(outer);
      Window w = dialog.getWindow();
      w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
      w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
      w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
      w.setDimAmount(.62f);
      dialog.setCanceledOnTouchOutside(true);
    }

    /** A line for each of many things, under what is in the body. Only the ones on the screen exist. */
    public Sheet rows(int n, Rows of) {
      return rows(() -> n, of);
    }

    /** The same, when more of them may come: again() asks how many there are now. */
    public Sheet rows(final Many now, final Rows of) {
      single();
      scroll.removeView(body);
      outer.removeView(scroll);
      many = new ListView(a);
      many.setCacheColorHint(Color.TRANSPARENT);
      many.setSelector(new ColorDrawable(Color.TRANSPARENT));
      many.setDivider(null);
      many.setItemsCanFocus(true);
      many.setVerticalFadingEdgeEnabled(false);
      body.setPadding(body.getPaddingLeft(), body.getPaddingTop(), body.getPaddingRight(), dp(4));
      body.setLayoutParams(new AbsListView.LayoutParams(-1, -2));
      many.addHeaderView(body, null, false);
      View end = new View(a);
      end.setLayoutParams(new AbsListView.LayoutParams(-1, dp(18)));
      many.addFooterView(end, null, false);
      many.setAdapter(
          new BaseAdapter() {
            public int getCount() {
              return now.many();
            }

            public Object getItem(int i) {
              return i;
            }

            public long getItemId(int i) {
              return i;
            }

            public boolean areAllItemsEnabled() {
              return false;
            }

            public boolean isEnabled(int i) {
              return false; // Each line answers for itself.
            }

            public View getView(int i, View old, ViewGroup parent) {
              FrameLayout f = (FrameLayout) old;
              if (f == null) {
                f = new FrameLayout(a);
                f.setPadding(dp(20), 0, dp(20), 0);
              }
              View v = of.row(i, f.getChildAt(0));
              if (v.getParent() != f) {
                f.removeAllViews();
                f.addView(v, new FrameLayout.LayoutParams(-1, -2));
              }
              return f;
            }
          });
      many.setFastScrollEnabled(now.many() > 60);
      add(outer, many, FILL, WRAP, 1);
      return this;
    }

    /** The lines are asked for again: something in them changed. */
    public void again() {
      if (many != null) ((BaseAdapter) ((HeaderViewListAdapter) many.getAdapter()).getWrappedAdapter()).notifyDataSetChanged();
    }

    /** Only what is in the body again. */
    public void single() {
      if (many == null) return;
      many.setAdapter(null); // Lets go of the body.
      many.removeHeaderView(body);
      outer.removeView(many);
      many = null;
      body.setAccessibilityDelegate(null); // The list spoke for it, and who hears the screen would find it empty.
      body.setPadding(body.getPaddingLeft(), body.getPaddingTop(), body.getPaddingRight(), dp(20));
      scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
      add(outer, scroll, FILL, WRAP, 1);
    }

    /** To line i. Below zero: to the top of everything. */
    public void to(int i) {
      if (many != null) many.setSelection(i < 0 ? 0 : i + 1);
      else if (i < 0) scroll.scrollTo(0, 0);
    }

    /** Another name. */
    public Sheet call(String name) {
      if (named != null) named.setText(name);
      return this;
    }

    public Sheet wide(int most) {
      widest = most;
      return this;
    }

    /** Nobody takes a picture of what is typed here. */
    public Sheet guarded() {
      dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
      return this;
    }

    public TextView say(CharSequence s) {
      gap(body, 6);
      TextView v = put(body, text(s, 14.5f, Ink.MUTED));
      gap(body, 6);
      return v;
    }

    /** A button that takes the whole line, and closes this. */
    public TextView go(String s, String icon, int style, Runnable r) {
      return stay(
          s,
          icon,
          style,
          () -> {
            close();
            r.run();
          });
    }

    /** The same, leaving this open. */
    public TextView stay(String s, String icon, int style, Runnable r) {
      gap(body, 9);
      TextView v = button(s, icon, style, r);
      if (icon != null) v.setGravity(Gravity.CENTER_VERTICAL);
      return put(body, v);
    }

    public Sheet show() {
      if (a.isFinishing()) return this;
      dialog.setOnDismissListener(
          d -> {
            open.remove(this);
            Gate.sheet(a, dialog, false);
            if (onClose != null) onClose.run();
          });
      dialog.show();
      open.add(this);
      fit();
      Gate.sheet(a, dialog, true);
      return this;
    }

    public boolean on() {
      return dialog.isShowing();
    }

    public void close() {
      if (dialog.isShowing()) dialog.dismiss();
    }

    public void fit() {
      int w = dp(Math.min(width() - 28, widest)), h = dp(height() - 36);
      outer.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST));
      dialog.getWindow().setLayout(w, Math.min(h, outer.getMeasuredHeight()));
    }
  }

  /** The tablet was turned: what is open is measured again. */
  public void turned() {
    for (Sheet s : new ArrayList<>(open)) if (s.on()) s.fit();
  }

  public void closeAll() {
    for (Sheet s : new ArrayList<>(open)) s.close();
  }

  public Sheet confirm(String name, String what, String yes, Runnable r) {
    return confirm(name, what, yes, MAIN, r);
  }

  public Sheet confirm(String name, String what, String yes, int style, Runnable r) {
    Sheet s = sheet(name);
    s.say(what);
    gap(s.body, 10);
    LinearLayout two = row();
    add(two, button(T.s("Cancel"), SECOND, s::close), 0, WRAP, 1);
    gap(two, 10);
    add(
        two,
        button(
            yes,
            style,
            () -> {
              s.close();
              r.run();
            }),
        0,
        WRAP,
        1);
    put(s.body, two);
    return s.show();
  }

  public interface Said {
    void it(String s);
  }

  public Sheet ask(String name, String hint, String value, String yes, Said said) {
    Sheet s = sheet(name);
    EditText v = field(hint, value);
    v.setSingleLine();
    gap(s.body, 6);
    put(s.body, v);
    Runnable r =
        () -> {
          String t = v.getText().toString().trim();
          s.close();
          if (!t.isEmpty()) said.it(t);
        };
    enter(v, r);
    gap(s.body, 5);
    s.stay(yes, null, MAIN, r);
    s.show();
    keyboard(v);
    return s;
  }

  /** One out of a list. */
  public Sheet choose(String name, List<String> names, int on, Pick pick) {
    Sheet s = sheet(name);
    if (names.size() > 30) {
      // Some hundreds of series, or thousands.
      s.rows(names.size(), (i, old) -> option(s, old, names.get(i), i, i == on, pick)).show();
      if (on > 6) s.to(on - 3);
      return s;
    }
    for (int i = 0; i < names.size(); i++) put(s.body, option(s, null, names.get(i), i, i == on, pick));
    return s.show();
  }

  private TextView option(Sheet s, View old, String name, int n, boolean on, Pick pick) {
    TextView v = (TextView) old;
    if (v == null || on || v.isSelected()) {
      v = words(name, 15.5f, on ? accent : Ink.TEXT, on ? semi : regular);
      v.setMinHeight(dp(48));
      v.setBackground(Ink.touch(density, on ? Ink.alpha(accent, .1f) : 0x00101010, 9, 0));
      pad(v, 12, 9);
      if (on) v.setCompoundDrawables(null, null, glyph("check", 18, accent), null);
      v.setSelected(on);
    } else v.setText(name);
    act(
        v,
        () -> {
          s.close();
          pick.at(n);
        });
    return v;
  }

  // ---- A word that comes and goes ---------------------------------------------------------

  private Toast last;

  public void toast(String s) {
    if (a.isFinishing() || Gate.isShut()) return;
    if (last != null) last.cancel();
    TextView v = words(s, 14.5f, Ink.TEXT, medium);
    v.setGravity(Gravity.CENTER);
    v.setMaxWidth(dp(Math.min(width() - 60, 460)));
    pad(v, 20, 13);
    v.setBackground(Ink.box(density, 0xf21f2d3e, 24, 0xff415168));
    last = new Toast(a.getApplicationContext());
    last.setView(v);
    last.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, dp(92));
    last.setDuration(s.length() > 46 ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT);
    last.show();
  }
}
