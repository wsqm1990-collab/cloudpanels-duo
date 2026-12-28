package os.cloudpanels.reader;

import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/** His own MEGA in the library: entering with the e-mail and the password, choosing a folder, leaving. */
final class Mine {
  /** Up to so many folders as plain lines. With more, only the ones on the screen exist. */
  private static final int FEW = 24;
  private final Home a;
  private final Kit k;

  Mine(Home a) {
    this.a = a;
    k = a.k;
  }

  static boolean open() {
    return Account.email() != null && !Account.over;
  }

  /** To the folders. When it is not open yet, he enters first. */
  void go() {
    if (open()) choose();
    else enter();
  }

  // ---- Entering ---------------------------------------------------------------------------------

  /** The shelf of games sent him here only to enter: then it is back to it, and not to the comics. */
  private boolean passing() {
    return a.getIntent().getBooleanExtra("volta", false);
  }

  void enter() {
    final String before = Account.email();
    final Kit.Sheet s = k.sheet(before == null ? T.s("Sign in to MEGA") : T.s("Sign in to MEGA again")).guarded();
    s.say(T.s("The same email and password as in MEGA. Then you choose the folder, and it opens by itself every day."));
    final EditText mail =
        k.field(T.s("MEGA email"), before == null ? "" : before, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 254);
    final EditText pass = k.secret(T.s("MEGA password")), code = k.field(T.s("6-number code"), "", InputType.TYPE_CLASS_NUMBER, 6);
    for (EditText v : new EditText[] {mail, code}) {
      v.setSingleLine();
      v.setMinimumHeight(k.dp(50));
      v.setSaveEnabled(false);
    }
    k.put(s.body, mail);
    k.gap(s.body, 9);
    LinearLayout r = k.row();
    k.add(r, pass, 0, -2, 1);
    k.gap(r, 6);
    final boolean[] seen = {false};
    final ImageView eye = k.icon("eye", T.s("Show the password"), 21, Ink.MUTED, 0, null);
    k.act(
        eye,
        () -> {
          seen[0] = !seen[0];
          int at = Math.max(0, pass.getSelectionEnd());
          pass.setTransformationMethod(seen[0] ? null : PasswordTransformationMethod.getInstance());
          pass.setSelection(Math.min(at, pass.length()));
          eye.setImageDrawable(k.glyph(seen[0] ? "noeye" : "eye", 21, seen[0] ? k.accent : Ink.MUTED));
          eye.setContentDescription(seen[0] ? T.s("Hide the password") : T.s("Show the password"));
        });
    eye.setFocusable(false);
    k.add(r, eye, 48, 50);
    k.put(s.body, r);
    k.gap(s.body, 9);
    k.put(s.body, code);
    code.setVisibility(View.GONE);
    final TextView two = k.button(T.s("I use two-factor authentication"), Kit.GHOST, null);
    two.setTextColor(Ink.MUTED);
    two.setTextSize(13.5f);
    k.act(
        two,
        () -> {
          two.setVisibility(View.GONE);
          code.setVisibility(View.VISIBLE);
          s.fit();
          code.requestFocus();
        });
    k.put(s.body, two);
    final TextView say = s.say("");
    say.setTextColor(Ink.WARM);
    say.setVisibility(View.GONE);
    final TextView[] go = new TextView[1];
    final boolean[] busy = {false};
    final Thread[] on = new Thread[1];
    s.dialog.setCanceledOnTouchOutside(false); // The wait may be long, and a hand may rest there.
    s.onClose =
        () -> {
          if (on[0] != null) on[0].interrupt();
          if (passing()) a.finish();
        };
    Runnable ok =
        () -> {
          if (busy[0]) return;
          String who = mail.getText().toString().trim(), secret = pass.getText().toString(), number = code.getText().toString().trim();
          String wrong =
              who.indexOf('@') < 1 || secret.isEmpty()
                  ? T.s("Fill in the email and the password.")
                  : !number.isEmpty() && number.length() != 6 ? T.s("The code has 6 numbers.") : "";
          say.setText(wrong);
          say.setTextColor(Ink.WARM);
          say.setVisibility(wrong.isEmpty() ? View.GONE : View.VISIBLE);
          s.fit();
          if (!wrong.isEmpty()) return;
          busy[0] = true;
          go[0].setEnabled(false);
          go[0].setText(T.s("Signing in…"));
          watch(s, say, busy);
          on[0] =
              new Thread("mega") {
                public void run() {
                  Library.polite(); // The sum that MEGA asks for takes all that the processor gives.
                  boolean kept = false;
                  Throwable bad = null;
                  try {
                    kept = Account.enter(who, secret, number);
                  } catch (Throwable e) {
                    bad = e;
                  }
                  final boolean stays = kept;
                  final Throwable why = bad;
                  a.main(() -> entered(s, mail, pass, code, two, say, go[0], busy, stays, why));
                }
              };
          on[0].start();
        };
    k.enter(mail, pass::requestFocus); // By itself, Android goes to what is below the last letter, whatever it is.
    k.enter(pass, () -> {
      if (code.getVisibility() == View.VISIBLE && code.length() == 0) code.requestFocus();
      else ok.run();
    });
    k.enter(code, ok);
    go[0] = s.stay(T.s("Sign in"), null, Kit.MAIN, ok);
    k.gap(s.body, 5);
    s.say(T.s("The password is used only for this sign-in, directly with MEGA, and is not kept on the tablet. The app only reads: nothing changes in your MEGA."));
    s.show();
    s.dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); // MEGA may ask for a long sum.
    k.keyboard(before == null ? mail : pass);
  }

  /** While waiting, whether it is for the sum that MEGA asks for now and then. */
  private void watch(Kit.Sheet s, TextView say, boolean[] busy) {
    if (!s.on() || !busy[0]) return;
    if (Cloud.solving && say.getVisibility() != View.VISIBLE) {
      say.setText(T.s("MEGA asks for a check when someone signs in, and the tablet is answering by itself. It can take a minute or two: leave this screen open."));
      say.setTextColor(Ink.TEXT);
      say.setVisibility(View.VISIBLE);
      s.fit();
    }
    say.postDelayed(() -> watch(s, say, busy), 700);
  }

  private void entered(Kit.Sheet s, EditText mail, EditText pass, EditText code, View two, TextView say, TextView go, boolean[] busy, boolean kept, Throwable bad) {
    busy[0] = false;
    if (!s.on()) {
      // He gave up while it was entering.
      if (bad == null) new Thread(Account::leave, "mega").start();
      return;
    }
    if (bad == null) {
      pass.setText("");
      code.setText("");
      mail.setText("");
      s.close();
      if (!kept) k.toast(T.s("You are in. Android did not let the sign-in be saved: it is good only until the app closes."));
      boolean any = false;
      for (Library.Root r : a.lib.roots)
        if (r.mine()) {
          any = true;
          a.lib.look(r, null);
        }
      a.hall.changed(false);
      if (passing()) return;
      if (!any) choose();
      else if (kept) k.toast(T.s("Account open. Your folders are being updated."));
      return;
    }
    go.setEnabled(true);
    go.setText(T.s("Sign in"));
    String m = String.valueOf(bad.getMessage());
    boolean steps = m.equals("mega-26") || m.equals("mega-5");
    if (steps) {
      two.setVisibility(View.GONE);
      code.setVisibility(View.VISIBLE);
      code.setText("");
      code.requestFocus();
    } else if (m.equals("mega-9") || m.equals("mega-2")) pass.requestFocus();
    say.setText(Trouble.entering(bad));
    say.setTextColor(Ink.WARM);
    say.setVisibility(View.VISIBLE);
    s.fit();
  }

  // ---- Choosing a folder ----------------------------------------------------------------------------

  void choose() {
    Kit.Sheet s = k.sheet(T.s("Choose the comics folder")).wide(600);
    show(s, null, new ArrayList<Account.Folder>(), true);
    s.show();
  }

  /** Goes into a folder. way: the ones above it, from the top. id: null is the top. */
  private void show(Kit.Sheet s, String id, List<Account.Folder> way, boolean fresh) {
    s.single();
    s.body.removeAllViews();
    k.gap(s.body, 8);
    LinearLayout r = k.row();
    k.add(r, new ProgressBar(a), 42, 42);
    k.gap(r, 16);
    TextView say = k.text(T.s("Fetching your folders from MEGA…"), 14.5f, Ink.MUTED);
    k.add(r, say, 0, -2, 1);
    k.put(s.body, r);
    k.gap(s.body, 8);
    if (s.on()) s.fit();
    final boolean[] busy = {true};
    if (fresh) counting(s, say, busy);
    new Thread("mega") {
      public void run() {
        Library.polite();
        Account.Folder found = null;
        Throwable bad = null;
        try {
          found = Account.open(id, fresh);
        } catch (Throwable e) {
          bad = e;
        }
        final Account.Folder here = found;
        final Throwable why = bad;
        a.main(
            () -> {
              busy[0] = false;
              if (!s.on()) return;
              if (why == null) list(s, here, way);
              else trouble(s, id, way, why);
            });
      }
    }.start();
  }

  /** The first time, a large account takes a while: how far it is. */
  private void counting(Kit.Sheet s, TextView say, boolean[] busy) {
    a.handler.postDelayed(
        () -> {
          if (!busy[0] || !s.on()) return;
          int n = Account.passed;
          say.setText(Cloud.solving ? Links.SOLVING : n < 500 ? T.s("Fetching your folders from MEGA…") : T.s("Fetching your folders from MEGA…\n{0}", String.format(T.locale, T.s("%,d items seen"), n)));
          counting(s, say, busy);
        },
        600);
  }

  private void trouble(Kit.Sheet s, String id, List<Account.Folder> way, Throwable why) {
    s.body.removeAllViews();
    s.say(Trouble.of(why));
    if (!open()) s.go(T.s("Sign in again"), "lock", Kit.MAIN, this::enter);
    else s.stay(T.s("Try again"), "sync", Kit.MAIN, () -> show(s, id, way, true));
    s.go(T.s("Close"), null, Kit.SECOND, () -> {});
    s.fit();
  }

  private void list(Kit.Sheet s, Account.Folder here, List<Account.Folder> way) {
    s.body.removeAllViews();
    LinearLayout crumbs = k.row();
    for (int i = 0; i <= way.size(); i++) {
      final int at = i;
      boolean last = i == way.size();
      Account.Folder f = last ? here : way.get(i);
      if (i > 0) k.add(crumbs, k.text("/", 14, Ink.DIM), -2, -2);
      TextView v = k.one(last ? k.strong(f.name, 14.5f, Ink.TEXT) : k.text(f.name, 14.5f, k.accent));
      v.setMinHeight(k.dp(40));
      v.setMaxWidth(k.dp(230));
      k.pad(v, 8, 6);
      if (!last) k.act(v, () -> show(s, f.id, new ArrayList<>(way.subList(0, at)), false));
      k.add(crumbs, v, -2, -2);
    }
    final HorizontalScrollView along = new HorizontalScrollView(a);
    along.setHorizontalScrollBarEnabled(false);
    along.addView(crumbs);
    k.put(s.body, along);
    a.main(() -> along.fullScroll(View.FOCUS_RIGHT));
    boolean top = way.isEmpty();
    if (here.comics > 0)
      s.go(top ? T.s("Use the whole MEGA") : T.s("Use this folder"), "check", top ? Kit.SECOND : Kit.MAIN, () -> use(here));
    s.say(
        here.comics == 0
            ? T.s("No comics in here.")
            : (here.comics == 1 ? T.s("1 comic here, counting the folders inside.") : String.format(T.locale, T.s("%,d comics here, counting the folders inside."), here.comics)) + (here.inside.isEmpty() ? "" : T.s(" Tap a folder to go into it.")));
    List<Account.Folder> up = new ArrayList<>(way);
    up.add(here);
    // The ones with comics first: the others are the photos and the papers of his life.
    final List<Account.Folder> rows = new ArrayList<>();
    for (int pass = 0; pass < 2; pass++) for (Account.Folder f : here.inside) if (f.comics > 0 == (pass == 0)) rows.add(f);
    if (rows.size() <= FEW) for (Account.Folder f : rows) k.line(s.body, "folder", f.name, inside(f), () -> show(s, f.id, up, false));
    if (!top) {
      Account.Folder above = way.get(way.size() - 1);
      s.stay(T.s("Back"), "back", Kit.GHOST, () -> show(s, above.id, new ArrayList<>(way.subList(0, way.size() - 1)), false));
    }
    if (rows.size() > FEW)
      s.rows(rows.size(), (i, old) -> k.line(old, "folder", rows.get(i).name, inside(rows.get(i)), () -> show(s, rows.get(i).id, up, false)));
    s.fit();
    s.to(-1);
  }

  private static String inside(Account.Folder f) {
    return f.comics == 0 ? T.s("No comics") : f.comics == 1 ? T.s("1 comic") : String.format(T.locale, T.s("%,d comics"), f.comics);
  }

  private void use(Account.Folder f) {
    a.links.fetch(Account.HERE + f.id);
  }

  // ---- The account -------------------------------------------------------------------------------------

  void manage() {
    String who = Account.email();
    if (who == null) {
      enter();
      return;
    }
    Kit.Sheet s = k.sheet(T.s("MEGA account"));
    s.say(who + "\n" + (Account.over ? T.s("MEGA ended this sign-in. Sign in again to update the folders and open the comics.") : T.s("Open on this tablet. The password is not kept, and the app only reads: nothing changes in your MEGA.")));
    if (Account.over) s.go(T.s("Sign in again"), "lock", Kit.MAIN, this::enter);
    else s.go(T.s("Choose a folder"), "folder", Kit.MAIN, this::choose);
    s.go(
        T.s("Sign out on this tablet"),
        null,
        Kit.DANGER,
        () ->
            k.confirm(
                T.s("Sign out of MEGA?"),
                T.s("The folders of the account leave the library on this tablet. Nothing changes in MEGA. The comics saved on the card and the pages where you stopped stay here."),
                T.s("Sign out"),
                Kit.DANGER,
                this::leave));
    s.show();
  }

  private void leave() {
    for (Library.Root r : new ArrayList<>(a.lib.roots)) if (r.mine()) a.lib.forget(r);
    a.covers.clear();
    a.work.execute(a.stash::clear);
    new Thread("mega") {
      public void run() {
        Account.leave();
        a.main(
            () -> {
              k.toast(T.s("Signed out of MEGA on this tablet"));
              a.hall.changed(false);
            });
      }
    }.start();
  }
}
