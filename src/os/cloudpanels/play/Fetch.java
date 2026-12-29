package os.cloudpanels.play;

import android.os.Handler;
import android.os.Looper;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;
import os.cloudpanels.reader.Depot;

/** The games that he has in MEGA: the list, a look inside the ones in doubt, and why one of them is not there. */
final class Fetch {
  interface Ask {
    Depot.Found of() throws Exception;
  }

  interface Bring {
    void it(List<Depot.Item> some);
  }

  /** How many of the ones in doubt are looked into by themselves each time; the others, when he taps them. */
  private static final int MANY = 40;

  private final Arcade a;
  private final Kit k;
  private final Games games;
  private final Bring bring;
  private final Handler main = new Handler(Looper.getMainLooper());
  /** The ones to bring, and all the others that could be games. Only on the main thread. */
  private final List<Depot.Item> fresh = new ArrayList<>(), rest = new ArrayList<>();
  private final Map<Depot.Item, Peek> seen = new HashMap<>();
  private final Set<Depot.Item> on = new LinkedHashSet<>();
  private String who;
  private boolean had;
  private Kit.Sheet s, others;
  private TextView every, some, looks, count;
  /** What is typed to find one among the others. */
  private String word = "";
  private final List<Depot.Item> shown = new ArrayList<>();
  private volatile boolean stop;
  /** They were all looked into, as far as the connection let. */
  private boolean looked;
  private final Blocks[] looking = new Blocks[1];

  Fetch(Arcade a, Kit k, Games games, Bring bring) {
    this.a = a;
    this.k = k;
    this.games = games;
    this.bring = bring;
  }

  /** enter: where one goes to open the account, when that is what is missing. */
  void start(String name, Ask ask, Runnable enter) {
    s = k.sheet(name).wide(600);
    s.onClose = this::over;
    wait(s, T.s("Asking MEGA…"));
    s.show();
    new Thread("mega") {
      public void run() {
        Depot.Found got = null;
        Throwable bad = null;
        boolean in = true;
        try {
          if (enter != null) {
            os.cloudpanels.reader.Shelves.of(a);
            in = Depot.open();
          }
          if (in) sort(got = ask.of());
        } catch (Throwable e) {
          bad = e;
        }
        Throwable why = bad;
        boolean entered = in;
        main.post(() -> {
          if (!s.on()) return;
          s.body.removeAllViews();
          if (!entered) {
            s.say(T.s("Sign in to your MEGA first, with the email and the password. It is the same sign-in of the comics."));
            s.go(T.s("Sign in to MEGA"), "lock", Kit.MAIN, enter);
          } else if (why != null) {
            s.say(Depot.trouble(why));
            s.go(T.s("Try again"), "sync", Kit.MAIN, () -> new Fetch(a, k, games, bring).start(name, ask, enter));
          } else list();
          s.fit();
        });
      }
    }.start();
  }

  private void wait(Kit.Sheet s, String what) {
    k.gap(s.body, 8);
    LinearLayout r = k.row();
    k.add(r, new ProgressBar(a), 42, 42);
    k.gap(r, 16);
    k.add(r, k.text(what, 14.5f, Ink.MUTED), 0, -2, 1);
    k.put(s.body, r);
    k.gap(s.body, 8);
  }

  private void over() {
    stop = true;
    Blocks b = looking[0];
    if (b != null) b.stop = true;
  }

  // ---- What there is ----------------------------------------------------------------------------------------------------------

  /** Before anything is on the screen: what is already here, and what was seen inside of the others another day. */
  private void sort(Depot.Found f) {
    who = f.who;
    had = !f.games.isEmpty();
    for (List<Depot.Item> l : Arrays.asList(f.games, f.doubts))
      for (Depot.Item i : l) {
        if (Carrier.has(games, i)) {
          had = true;
          continue;
        }
        Peek o = Peek.had(a, i);
        if (o != null) seen.put(i, o);
        ((o != null ? o.games > 0 : l == f.games) ? fresh : rest).add(i);
      }
    rest.addAll(f.shut);
  }

  /** The ones to look into: the ones on the list that are still a riddle, and the likeliest of the others. */
  private List<Depot.Item> riddles() {
    List<Depot.Item> l = new ArrayList<>();
    if (looked) return l;
    for (Depot.Item i : fresh) if (!seen.containsKey(i) && !plain(i)) l.add(i);
    for (Depot.Item i : rest) if (!seen.containsKey(i) && i.why == 0 && l.size() < MANY) l.add(i);
    return l.size() > MANY ? l.subList(0, MANY) : l;
  }

  /** The name says it all: there is nothing to look for inside. */
  private static boolean plain(Depot.Item i) {
    Machine m = Machine.named(i.name);
    return i.hint == Hint.GAME && m != null && !m.disc();
  }

  private void list() {
    List<Depot.Item> riddles = riddles();
    if (fresh.isEmpty() && riddles.isEmpty()) {
      s.say(had ? T.s("All the games that I found there are already on the shelf.") : T.s("I found no games there."));
      s.go(T.s("OK"), null, Kit.MAIN, () -> {});
      if (!rest.isEmpty() || who != null) s.stay(T.s("My game is not here"), "search", Kit.SECOND, this::others);
      return;
    }
    s.say(T.s("They come to the card, and are played without internet. In MEGA nothing changes."));
    every = s.go("", "save", Kit.MAIN, () -> bring.it(new ArrayList<>(fresh)));
    some = s.stay("", null, Kit.SECOND, () -> {
      if (on.isEmpty()) return;
      s.close();
      bring.it(new ArrayList<>(on));
    });
    s.stay(T.s("My game is not here"), "search", Kit.SECOND, this::others);
    looks = s.say("");
    looks.setVisibility(riddles.isEmpty() ? View.GONE : View.VISIBLE);
    s.rows(fresh::size, (i, old) -> {
      Depot.Item it = fresh.get(i);
      View v = k.line(old, "cart", Hint.title(it.name, it.place), kind(it), () -> {
        if (!on.remove(it)) on.add(it);
        told();
      });
      v.setAlpha(1);
      v.setBackground(on.contains(it) ? Ink.box(k.density, Ink.alpha(Ink.LIME, .14f), 12, Ink.alpha(Ink.LIME, .5f)) : null);
      return v;
    });
    told();
    look(riddles);
  }

  private void told() {
    long sum = 0;
    for (Depot.Item i : fresh) sum += i.size;
    boolean one = fresh.size() == 1;
    every.setText(one ? T.s("Bring it") : T.s("Bring all: {0} games, {1} MB", fresh.size(), Math.max(1, sum >> 20)));
    every.setVisibility(fresh.isEmpty() ? View.GONE : View.VISIBLE);
    int n = on.size();
    some.setText(n == 0 ? T.s("Or tap the ones you want") : n == 1 ? T.s("Bring the one chosen") : T.s("Bring the {0} chosen", n));
    some.setVisibility(fresh.size() < 2 ? View.GONE : View.VISIBLE);
    s.again();
    if (others != null && others.on()) find();
  }

  /** What it is, as far as is known. */
  private String kind(Depot.Item i) {
    Peek l = seen.get(i);
    Machine m = Machine.named(i.name);
    String e = Machine.ending(Hint.whole(i.files().get(0).name));
    String what = l != null && l.games > 0 ? l.what() : m != null && !m.disc() ? m.title() : i.hint == Hint.GAME || Disc.track(e) || Disc.whole(e) ? Machine.PS1.title() : e.toUpperCase(Locale.US);
    return what + "   ·   " + size(i.size);
  }

  private static String size(long n) {
    return n >= 1 << 30 ? String.format(T.locale, "%.1f GB", n / 1073741824f) : n >= 1 << 20 ? String.format(T.locale, "%.1f MB", n / 1048576f) : (n >> 10) + " KB";
  }

  // ---- A look inside ------------------------------------------------------------------------------------------------------------

  /** One at a time, for as long as the list is on the screen. */
  private void look(List<Depot.Item> l) {
    if (l.isEmpty()) return;
    List<Depot.Item> all = new ArrayList<>(l);
    looks.setText(T.s("Looking inside the files that may be games: {0} of {1}", 1, all.size()));
    new Thread("olhar") {
      public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        int bad = 0;
        for (int n = 0; n < all.size() && !stop && bad < 3; n++) {
          Depot.Item i = all.get(n);
          int now = n + 1;
          main.post(() -> {
            if (s.on()) looks.setText(T.s("Looking inside the files that may be games: {0} of {1}", now, all.size()));
          });
          try {
            Peek o = Peek.at(i, looking);
            o.keep(a, i, null);
            main.post(() -> seen(i, o));
            bad = 0;
          } catch (Throwable e) {
            if (!stop) android.util.Log.w("duo", "olhar", e);
            bad++;
          }
        }
        looking[0] = null;
        main.post(() -> {
          looked = true;
          if (!s.on()) return;
          looks.setVisibility(View.GONE);
          if (fresh.isEmpty()) {
            s.single();
            s.body.removeAllViews();
            list();
          }
          s.fit();
        });
      }
    }.start();
  }

  private void seen(Depot.Item i, Peek o) {
    if (o.why == Crate.FAR || o.why == Crate.STOPPED) return;
    seen.put(i, o);
    boolean here = fresh.contains(i);
    if (o.games > 0 && !here) {
      rest.remove(i);
      fresh.add(i);
    } else if (o.games == 0 && here) {
      fresh.remove(i);
      on.remove(i);
      rest.add(0, i);
    }
    if (!s.on() || every == null) return;
    told();
    if (fresh.size() < 12) s.fit();
  }

  // ---- The one that is not there --------------------------------------------------------------------------------------------------

  private void others() {
    word = "";
    others = k.sheet(T.s("My game is not here")).wide(600);
    others.say(rest.isEmpty() ? T.s("There is no other file there that could be a game.") : T.s("These are the other files that could be games, and why they are not on the list. Tap one, and I look inside without bringing it."));
    if (who != null) others.say(T.s("This is the MEGA of {0}. If the game is in another account, sign in to that one, where the comics are.", who));
    if (rest.size() > 8) {
      EditText v = k.field(T.s("Part of its name"), "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 60);
      v.setSingleLine();
      k.gap(others.body, 4);
      k.put(others.body, v);
      v.addTextChangedListener(new TextWatcher() {
        public void beforeTextChanged(CharSequence c, int a, int b, int n) {}

        public void onTextChanged(CharSequence c, int a, int b, int n) {}

        public void afterTextChanged(Editable e) {
          word = e.toString().trim();
          find();
        }
      });
      k.gap(others.body, 8);
      count = others.say("");
    } else count = null;
    if (rest.isEmpty()) others.go(T.s("OK"), null, Kit.MAIN, () -> {});
    else others.rows(shown::size, (i, old) -> {
      Depot.Item it = shown.get(i);
      return k.line(old, "file", it.name, about(it), () -> peek(it));
    });
    find();
    others.show();
  }

  private void find() {
    shown.clear();
    String w = os.cloudpanels.reader.ArchiveIndex.norm(word);
    for (Depot.Item i : rest) if (w.isEmpty() || os.cloudpanels.reader.ArchiveIndex.norm(i.place + " " + i.name).contains(w)) shown.add(i);
    if (count != null) count.setText(shown.size() == 1 ? T.s("1 file") : T.s("{0} files", shown.size()));
    others.again();
  }

  private String about(Depot.Item i) {
    String place = i.place.replaceFirst("^MEGA / ", "");
    return place + "   ·   " + size(i.size) + "\n" + reason(i);
  }

  private String reason(Depot.Item i) {
    Peek l = seen.get(i);
    return i.why != 0 ? Peek.words(i.why) : l != null ? l.words() : T.s("Tap to look inside.");
  }

  /** One that he chose, seen inside now. */
  private void peek(Depot.Item i) {
    Kit.Sheet p = k.sheet(i.name).wide(560);
    if (i.why != 0 || seen.containsKey(i)) {
      p.say(reason(i));
      p.say(i.place + "   ·   " + size(i.size));
      p.go(T.s("OK"), null, Kit.MAIN, () -> {});
      p.show();
      return;
    }
    wait(p, T.s("Looking inside, without bringing it…"));
    Blocks[] mine = new Blocks[1];
    p.onClose = () -> {
      if (mine[0] != null) mine[0].stop = true;
    };
    p.show();
    new Thread("olhar") {
      public void run() {
        Peek got = null;
        Throwable bad = null;
        try {
          (got = Peek.at(i, mine)).keep(a, i, null);
        } catch (Throwable e) {
          bad = e;
        }
        Peek o = got;
        Throwable why = bad;
        main.post(() -> {
          if (o != null) seen(i, o);
          if (!p.on()) return;
          p.body.removeAllViews();
          p.say(why != null ? Depot.trouble(why) : o.games > 0 ? T.s("It is a game: {0}.", o.what()) : o.words());
          if (o != null && o.games > 0)
            p.go(T.s("Bring it"), "save", Kit.MAIN, () -> {
              if (others != null) others.close();
              s.close();
              bring.it(Collections.singletonList(i));
            });
          else p.go(T.s("OK"), null, Kit.MAIN, () -> {});
          p.fit();
        });
      }
    }.start();
  }
}
