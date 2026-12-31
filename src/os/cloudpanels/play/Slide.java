package os.cloudpanels.play;

import android.content.SharedPreferences;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/**
 * The control by sliding of one game, as he wants it: the button that the thumb holds, the one that it adds when it slides up, and the one
 * when it slides to the left. Here is only what he chose, and where it is kept; what each finger is doing is in Swipe. While there is none, or
 * it is turned off, the buttons are the ones of always.
 */
final class Slide {
  /** The glass is of the first player: the second one has a controller of his own. */
  private static final int VERSION = 1, PLAYER = 1;
  static final int LOW = 0, NORMAL = 1, HIGH = 2;
  private static final String[] SENSES = {"low", "normal", "high"};
  /** Up to so many letters fit beside a button. */
  static final int LONG = 12;

  /** Turned off, it waits for the next time. */
  boolean on = true;
  /** The one that stays down, and the ones that come with it: one bit each. 0: nothing. */
  int base, up, left;
  /** The short cut: two that go down together, under another finger. 0: there is none. */
  int one, two;
  int sense = NORMAL;
  /** A short answer of the motor, when the thumb gets to another button. */
  boolean shakes;
  /** What each one is for in this game, in his words. Empty: he did not say it. */
  String does = "", above = "", aside = "";

  // ---- Of which controller ---------------------------------------------------------------------------------------

  /** The controller of a game: the console, the buttons that there are to press and, in an arcade, which machine it is. */
  static final class Kind {
    final Machine m;
    final boolean six;
    private final int buttons;
    private final String board;

    /** buttons, board: only of an arcade. */
    Kind(Machine m, boolean six, int buttons, String board) {
      this.m = m;
      this.six = six;
      this.buttons = buttons;
      this.board = m == Machine.MAME ? board : "";
    }

    /** What it is called where things are kept. */
    String id() {
      return m == Machine.MD ? six ? "md-pad-6" : "md-pad-3" : m == Machine.MAME ? "mame-" + buttons : m.id + "-pad";
    }

    /** The ones that may be held, or come with it, by their names. Never the ones that begin or stop the game, or put a coin in it. */
    List<Machine.Knob> knobs() {
      List<Machine.Knob> l = new ArrayList<>();
      for (Machine.Knob[] some : new Machine.Knob[][] {m.face(six), m.shoulders()})
        for (Machine.Knob b : some) if (m != Machine.MAME || b.name.compareTo(String.valueOf(buttons)) <= 0) l.add(b);
      Collections.sort(l, (a, b) -> a.name.compareTo(b.name));
      return l;
    }

    /** 0: there is none with this name. */
    int bit(String name) {
      for (Machine.Knob b : knobs()) if (b.name.equals(name)) return 1 << b.bit;
      return 0;
    }

    String name(int bit) {
      for (Machine.Knob b : knobs()) if (1 << b.bit == bit) return b.name;
      return "";
    }

    /** "A + R", with the one that is held first. */
    String told(int held, int with) {
      return with == 0 ? name(held) : name(held) + " + " + name(with);
    }
  }

  /** In one line: what to do, and what comes of it. */
  String words(Kind q) {
    StringBuilder s = new StringBuilder(T.s("Hold {0}.", q.name(base)));
    if (up != 0) s.append(' ').append(T.s("Slide up: {0}.", q.told(base, up)));
    if (left != 0) s.append(' ').append(T.s("Slide left: {0}.", q.told(base, left)));
    return s.toString().replace(" + ", "\u00a0+\u00a0"); // The two of them stay on the same line.
  }

  Slide copy() {
    Slide s = new Slide();
    s.on = on;
    s.base = base;
    s.up = up;
    s.left = left;
    s.one = one;
    s.two = two;
    s.sense = sense;
    s.shakes = shakes;
    s.does = does;
    s.above = above;
    s.aside = aside;
    return s;
  }

  // ---- What he changes in it -----------------------------------------------------------------------------------------

  /** This one is held now. None of them comes with itself: the two change places, wherever they were. */
  void hold(int bit) {
    int was = base;
    base = bit;
    up = other(up, bit, was);
    left = other(left, bit, was);
    one = other(one, bit, was);
    two = other(two, bit, was);
  }

  private static int other(int b, int bit, int was) {
    return b == bit ? was : b == was ? bit : b;
  }

  /** What is above goes to the side, and the other way round, with their names. */
  void swap() {
    int b = up;
    up = left;
    left = b;
    String s = above;
    above = aside;
    aside = s;
  }

  /** The short cut always has two that are not the same: choosing for one of them what the other one is, they change places. */
  void couple(int a, int b) {
    if (a == b) {
      if (a == one) a = two;
      else b = one;
    }
    one = a;
    two = b;
  }

  /** There is one now, and it begins with what is most used; or there is none any more. */
  void couple(Kind q, boolean yes) {
    one = yes ? base : 0;
    two = !yes ? 0 : up != 0 ? up : left;
    if (yes && two == 0) for (Machine.Knob k : q.knobs()) if (1 << k.bit != one) two = 1 << k.bit;
  }

  // ---- To begin with --------------------------------------------------------------------------------------------------

  /** What a race needs most, in each console: one button that never comes up, and two others. title: of the game. */
  static Slide first(Kind q, String title) {
    Slide s = new Slide();
    String[] b = q.m == Machine.SNES ? new String[] {"B", "R", "A"} : q.m == Machine.MD ? new String[] {"B", "C", "A"} : q.m == Machine.GBA ? new String[] {"A", "R", "L"} : new String[] {"1", "2", "3"};
    s.base = q.bit(b[0]);
    s.up = q.bit(b[1]);
    s.left = q.bit(b[2]);
    String t = title.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", " ");
    if (t.contains("mario kart")) {
      s.does = T.s("Accelerate");
      s.above = T.s("Jump");
      s.aside = T.s("Item");
    } else if (q.m == Machine.GBA && t.contains("advanced adventure")) {
      s.left = 0;
      s.does = T.s("Jump");
      s.above = T.s("Power");
    }
    return s;
  }

  // ---- Where it is kept ----------------------------------------------------------------------------------------------------

  /** What was kept, and what was not right in it. */
  static final class Kept {
    /** Null: there is none, or it does not serve, and the buttons are the ones of always. */
    Slide slide;
    /** There was one, and it does not serve. */
    boolean broken;
    /** What he has to know of it. Empty: nothing. */
    String why = "";
  }

  private static String place(String game, Kind q) {
    return "deslize-" + game + "-" + PLAYER + "-" + q.id();
  }

  static Kept load(SharedPreferences p, String game, Kind q) {
    String s = p.getString(place(game, q), null);
    if (s != null) return read(s, game, q, false);
    if (q.m != Machine.MD) return new Kept();
    // The controller of six buttons has the three of the other one: what was chosen for one serves in the other, while it has nothing of its own.
    s = p.getString(place(game, new Kind(q.m, !q.six, 0, "")), null);
    return s == null ? new Kept() : read(s, game, q, true);
  }

  /** Piece by piece: one that does not serve goes out alone, and only without the one that is held is there nothing left. other: it is of the other controller of this console. */
  static Kept read(String text, String game, Kind q, boolean other) {
    Kept k = new Kept();
    JSONObject o;
    try {
      o = new JSONObject(text);
    } catch (JSONException | RuntimeException e) {
      return broken(k, T.s("What was kept for the slide control of this game could not be read, and the classic one stays. It was not erased."));
    }
    String way = o.optString("touchMode");
    if (o.optInt("version") != VERSION || !way.equals("slide") && !way.equals("classic")) return broken(k, T.s("The slide control of this game was kept by another version of the app, and the classic one stays. It was not erased."));
    if (!q.m.id.equals(o.optString("system")) || !game.equals(o.optString("gameId")) || o.optInt("player") != PLAYER || !other && !q.id().equals(o.optString("device")) || !q.board.equals(o.optString("machine")))
      return broken(k, T.s("The slide control that was kept is for another controller, and the classic one stays. It was not erased."));
    Slide s = new Slide();
    s.on = way.equals("slide");
    String held = o.optString("base");
    s.base = q.bit(held);
    if (s.base == 0) return broken(k, T.s("The slide control was to hold the button {0}, which this controller does not have, and the classic one stays.", held));
    JSONObject extra = o.optJSONObject("extra"), words = o.optJSONObject("labels");
    StringBuilder why = new StringBuilder();
    if (extra != null) {
      String a = none(extra, "up"), b = none(extra, "left");
      s.up = q.bit(a);
      s.left = q.bit(b);
      if (!a.isEmpty() && (s.up == 0 || s.up == s.base)) {
        s.up = 0;
        why.append(T.s("Sliding up does nothing: the button {0} does not work there.", a));
      }
      if (!b.isEmpty() && (s.left == 0 || s.left == s.base)) {
        s.left = 0;
        why.append(why.length() > 0 ? " " : "").append(T.s("Sliding left does nothing: the button {0} does not work there.", b));
      }
    }
    JSONArray two = o.optJSONArray("shortcut");
    if (two != null && two.length() > 0) {
      s.one = q.bit(two.optString(0));
      s.two = q.bit(two.optString(1));
      if (two.length() != 2 || s.one == 0 || s.two == 0 || s.one == s.two) {
        s.one = s.two = 0;
        why.append(why.length() > 0 ? " " : "").append(T.s("There is no shortcut: it had a button that is repeated, or that this controller does not have."));
      }
    }
    s.sense = Math.max(0, Arrays.asList(SENSES).indexOf(o.optString("sensitivity", "normal")));
    if (!SENSES[s.sense].equals(o.optString("sensitivity"))) s.sense = NORMAL;
    s.shakes = o.optBoolean("haptics");
    if (words != null) {
      s.does = cut(none(words, "base"));
      s.above = cut(none(words, "up"));
      s.aside = cut(none(words, "left"));
    }
    k.slide = s;
    k.why = why.toString();
    return k;
  }

  private static Kept broken(Kept k, String why) {
    k.broken = true;
    k.why = why;
    return k;
  }

  private static String none(JSONObject o, String name) {
    return o.isNull(name) ? "" : o.optString(name);
  }

  static String cut(String s) {
    s = s.replaceAll("[\\p{Cntrl}\\s]+", " ").trim();
    return s.length() > LONG ? s.substring(0, LONG).trim() : s;
  }

  String write(String game, Kind q) {
    try {
      JSONArray two = new JSONArray();
      if (one != 0) two.put(q.name(one)).put(q.name(this.two));
      return new JSONObject().put("version", VERSION).put("system", q.m.id).put("gameId", game).put("machine", q.board).put("player", PLAYER).put("device", q.id()).put("touchMode", on ? "slide" : "classic")
          .put("base", q.name(base)).put("extra", new JSONObject().put("up", q.name(up)).put("left", q.name(left))).put("shortcut", two).put("sensitivity", SENSES[sense]).put("haptics", shakes)
          .put("labels", new JSONObject().put("base", does).put("up", above).put("left", aside)).toString();
    } catch (JSONException never) {
      throw new IllegalStateException(never);
    }
  }

  void save(SharedPreferences p, String game, Kind q) {
    String at = place(game, q), was = p.getString(at, null);
    SharedPreferences.Editor e = p.edit();
    // One that nobody could read is not lost in silence: it stays beside the new one.
    if (was != null && read(was, game, q, false).broken) e.putString(at + "-antes", was);
    e.putString(at, write(game, q)).commit();
  }

  /** This game, and no other, goes back to the buttons of always. */
  static void forget(SharedPreferences p, String game) {
    SharedPreferences.Editor e = p.edit();
    for (String key : new ArrayList<>(p.getAll().keySet())) if (key.startsWith("deslize-" + game + "-")) e.remove(key);
    e.commit();
  }
}
