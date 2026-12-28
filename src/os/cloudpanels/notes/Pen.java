package os.cloudpanels.notes;

import android.app.Activity;
import android.content.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** What goes around writing with the pen to get typed words: how to have it, and what to do with more than one thing to keep. */
final class Pen {
  private Pen() {}

  interface Then {
    void is(List<Store.Item> kept);
  }

  /** Each line without what was drawn before it: a dash, a box, a dot. */
  static List<String> lines(String text) {
    List<String> out = new ArrayList<>();
    for (String s : text.split("\n")) {
      String t = s.replaceAll("^[\\s\\-•*□☐✓·]+", "").trim();
      if (!t.isEmpty()) out.add(t.length() > 200 ? t.substring(0, 200) : t);
    }
    return out;
  }

  /** What each day has, said in a line. */
  static String when(Store.Item i) {
    return Agenda.big(Days.near(i.day)) + (i.from >= 0 ? "  ·  " + i.when() : "") + (i.repeat != 0 ? "  ·  " + Store.REPEATS[i.repeat].toLowerCase(T.locale) : "");
  }

  /** As he likes them: his colour, and the reminder that he chose the last time. */
  static void dress(SharedPreferences p, Store.Item i) {
    i.color = p.getInt("agendaCor", Store.COLORS[0]);
    if (i.from >= 0) i.warn = p.getInt("agendaAviso", 30);
  }

  /** Many things on the same sheet: he sees all of them, and says which ones go to the agenda. */
  static void several(Kit k, SharedPreferences p, Store store, List<Store.Item> all, Then then) {
    Kit.Sheet s = k.sheet(all.size() == 1 ? T.s("For the planner") : T.s("I found {0} for the planner", all.size())).wide(520);
    s.say(T.s("Check before adding. To change something, touch it later, in the planner."));
    boolean[] on = new boolean[all.size()];
    Arrays.fill(on, true);
    TextView[] go = new TextView[1];
    for (int n = 0; n < all.size(); n++) {
      int at = n;
      Store.Item i = all.get(n);
      dress(p, i);
      LinearLayout r = k.pad(k.row(), 0, 7);
      View bar = new View(k.a);
      bar.setBackground(Ink.box(k.density, i.color, 2, 0));
      k.add(r, bar, 4, 34);
      k.gap(r, 12);
      LinearLayout t = k.col();
      k.put(t, k.most(k.strong(i.title, 16, Ink.TEXT), 2));
      k.gap(t, 3);
      k.put(t, k.text(when(i), 13.5f, Ink.SKY));
      k.add(r, t, 0, -2, 1);
      k.gap(r, 10);
      r.addView(k.flip(i.title, true, yes -> {
        on[at] = yes;
        int m = 0;
        for (boolean b : on) if (b) m++;
        go[0].setText(m == 0 ? T.s("Close") : m == 1 ? T.s("Add 1") : T.s("Add {0}", m));
      }));
      k.put(s.body, r);
    }
    go[0] = s.go(all.size() == 1 ? T.s("Add~3") : T.s("Add {0}", all.size()), "check", Kit.MAIN, () -> {
      List<Store.Item> kept = new ArrayList<>();
      for (int n = 0; n < on.length; n++) if (on[n]) kept.add(all.get(n));
      if (kept.isEmpty()) return;
      store.items.addAll(kept);
      store.changed();
      then.is(kept);
    });
    s.show();
  }

  /** Without the key of the AI: the keyboard may do it for free, and it is said how; and what the AI does better. */
  static void offer(Kit k, Runnable typed) {
    Activity a = k.a;
    String now = Settings.Secure.getString(a.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
    boolean samsung = now != null && now.startsWith("com.sec.android.inputmethod");
    Kit.Sheet s = k.sheet(T.s("From the pen to text")).wide(540);
    s.say(T.s("There are two ways to write by hand and get typed text."));
    part(k, s, "pen", T.s("With the tablet's keyboard"), T.s("Free and without internet. One word at a time."));
    String[] steps = samsung
        ? new String[] {T.s("Touch Write now: the keyboard opens."), T.s("Hold the gear key, near the space bar, and touch the handwriting picture."), T.s("Write in the box with the pen. The keyboard stays like this until you change it back.")}
        : new String[] {T.s("Touch Write now: the keyboard opens."), T.s("Hold the keyboard's options key and look for handwriting. Not every keyboard has it."), T.s("Write in the box with the pen.")};
    for (int i = 0; i < steps.length; i++) {
      LinearLayout r = k.row();
      r.setGravity(Gravity.TOP);
      k.gap(r, 58);
      k.add(r, k.strong((i + 1) + ".", 14, Ink.SKY), 20, -2);
      k.add(r, k.text(steps[i], 14, Ink.TEXT), 0, -2, 1);
      k.put(s.body, r);
      k.gap(s.body, 6);
    }
    s.go(T.s("Write now"), "pen", Kit.MAIN, typed);
    k.gap(s.body, 18);
    k.rule(s.body);
    k.gap(s.body, 10);
    part(k, s, "assistant", T.s("With AI"), T.s("You write the whole sentence, in cursive or print, and it picks out the day and the time by itself. It needs internet and your AI key, with credit. Each sheet costs about half a US cent."));
    s.go(T.s("Connect the AI"), "assistant", Kit.SECOND, () -> a.startActivity(new Intent().setClassName(a, "os.cloudpanels.reader.Home").putExtra("destino", "ia")));
    s.show();
  }

  private static void part(Kit k, Kit.Sheet s, String icon, String name, String about) {
    LinearLayout r = k.pad(k.row(), 0, 8);
    r.setGravity(Gravity.TOP);
    ImageView v = new ImageView(k.a);
    v.setScaleType(ImageView.ScaleType.CENTER);
    v.setImageDrawable(k.glyph(icon, 22, Ink.SKY));
    v.setBackground(Ink.box(k.density, 0x1c8fd3ff, 12, 0));
    k.add(r, v, 44, 44);
    k.gap(r, 14);
    LinearLayout t = k.col();
    k.put(t, k.strong(name, 16.5f, Ink.TEXT));
    k.gap(t, 3);
    k.put(t, k.text(about, 14, Ink.MUTED));
    k.add(r, t, 0, -2, 1);
    k.put(s.body, r);
  }
}
