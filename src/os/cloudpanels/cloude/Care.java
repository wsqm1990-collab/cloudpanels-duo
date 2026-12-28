package os.cloudpanels.cloude;

import android.content.*;
import android.content.pm.*;
import android.graphics.Typeface;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.concurrent.*;
import java.util.List;
import os.cloudpanels.play.Games;
import os.cloudpanels.reader.Health;
import os.cloudpanels.reader.Together;
import os.cloudpanels.reader.Updater;

/** Looking after the tablet: the account shared with the iPad, new versions, and what goes wrong. */
public final class Care {
  private Care() {}

  public static final String NAME = "CLOUDE OS";
  private static final Executor work = Executors.newSingleThreadExecutor();

  public static String version(Context c) {
    try {
      PackageInfo i = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
      return i.versionName + " (" + i.versionCode + ")";
    } catch (PackageManager.NameNotFoundException never) {
      return "";
    }
  }

  // ---- The first screen of the tablet ------------------------------------------------------

  private static ComponentName alias(Context c) {
    return new ComponentName(c, c.getPackageName() + ".Inicio");
  }

  public static boolean offered(Context c) {
    return c.getPackageManager().getComponentEnabledSetting(alias(c)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
  }

  /** The tablet turns on straight into this app. */
  public static boolean home(Context c) {
    if (!offered(c)) return false;
    ResolveInfo r = c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
    return r != null && r.activityInfo != null && c.getPackageName().equals(r.activityInfo.packageName);
  }

  public static void home(Kit k, boolean yes) {
    try {
      k.a.getPackageManager().setComponentEnabledSetting(
          alias(k.a),
          yes ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
          PackageManager.DONT_KILL_APP);
      k.a.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    } catch (RuntimeException e) {
      k.toast(T.s("Press the tablet's home button to choose the screen."));
    }
  }

  /** Says what will be asked before it is asked. */
  public static void settle(Kit k) {
    Kit.Sheet s = k.sheet(T.s("Use as the tablet's system"));
    s.say(T.s("The tablet starts straight into {0}. The home button also comes back here, from anywhere.", NAME));
    s.say(T.s("Android will ask which screen to use. Choose {0} and then “{1}”.", NAME, Quick.word(k.a, "android", "activity_resolver_use_always", T.s("Always"))));
    s.say(T.s("The Samsung home stays on the tablet. To go back to it, open Settings and tap Back to the Samsung home."));
    s.go(T.s("Continue"), null, Kit.MAIN, () -> home(k, true));
    s.go(T.s("Not now"), null, Kit.GHOST, () -> {});
    s.show();
  }

  public static void leave(Kit k) {
    k.confirm(
        T.s("Back to the Samsung home?"),
        T.s("Your comics, drawings and notes stay as they are. {0} will open from its icon.", NAME),
        T.s("Go back"),
        () -> home(k, false));
  }

  // ---- The reading shared with the iPad ----------------------------------------------------

  public static void account(Kit k, Runnable changed) {
    Together t = Together.of(k.a);
    Kit.Sheet s = k.sheet(T.s("Read along with the iPad"));
    if (!t.on()) {
      s.say(T.s("Sign in with your CloudPanels sync email and password, the same ones as on the iPad. A comic you leave on one device opens on the other at the same page."));
      s.guarded();
      EditText mail = k.field(T.s("Email"), t.email(), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 120);
      EditText pass = k.secret(T.s("Password"));
      k.put(s.body, mail);
      k.gap(s.body, 9);
      k.put(s.body, pass);
      TextView say = s.say("");
      say.setTextColor(Ink.WARM);
      say.setVisibility(View.GONE);
      TextView[] go = new TextView[1];
      Runnable enter =
          () -> {
            say.setVisibility(View.VISIBLE);
            if (mail.getText().toString().trim().isEmpty() || pass.length() == 0) {
              say.setText(T.s("Fill in the email and the password."));
              s.fit();
              return;
            }
            say.setText("");
            go[0].setEnabled(false);
            go[0].setText(T.s("Signing in…"));
            t.signIn(
                mail.getText().toString(),
                pass.getText().toString(),
                bad -> {
                  if (k.a.isFinishing() || !s.on()) return;
                  go[0].setEnabled(true);
                  go[0].setText(T.s("Sign in"));
                  if (bad != null) {
                    say.setText(bad);
                    s.fit();
                    return;
                  }
                  pass.setText("");
                  s.close();
                  if (changed != null) changed.run();
                  share(k);
                });
          };
      k.enter(pass, enter);
      go[0] = s.stay(T.s("Sign in"), null, Kit.MAIN, enter);
      s.say(T.s("The password is not kept on the tablet. CloudPanels on the iPad is not changed."));
      s.show();
      return;
    }
    s.say(t.email() + "\n" + t.state());
    s.go(T.s("Update now"), "sync", Kit.MAIN, () -> {
      t.soon(0);
      k.toast(T.s("Updating…"));
    });
    k.gap(s.body, 14);
    k.setting(s.body, null, T.s("Send to the iPad what I read here"), T.s("Only the page of each comic is sent."), k.flip(T.s("Send to the iPad"), t.gives(), t::gives));
    k.gap(s.body, 6);
    s.go(T.s("Sign out on this tablet"), null, Kit.SECOND, () ->
        k.confirm(T.s("Sign out?"), T.s("This tablet stops following the iPad. Nothing is deleted, here or there."), T.s("Sign out"), () ->
            t.signOut(() -> {
              if (changed != null) changed.run();
              k.toast(T.s("Signed out on this tablet"));
            })));
    s.show();
  }

  private static void share(Kit k) {
    Together t = Together.of(k.a);
    Kit.Sheet s = k.sheet(T.s("Done"));
    s.say(T.s("The pages where you stopped on the iPad already count here."));
    s.say(T.s("Do you want what you read here to show up on the iPad too? Only the page of each comic is sent: your collections and the rest stay as they are."));
    s.go(T.s("Yes, both ways"), null, Kit.MAIN, () -> {
      t.gives(true);
      k.toast(T.s("Tablet and iPad on the same page"));
    });
    s.go(T.s("Only bring from the iPad to here"), null, Kit.SECOND, () -> t.gives(false));
    s.show();
  }

  // ---- New versions -------------------------------------------------------------------------

  /** Found by itself, once a day. */
  public static Updater.Found fresh;
  private static boolean looking;

  public static void news(Context c, Runnable then) {
    SharedPreferences p = c.getSharedPreferences("prefs", 0);
    long day = System.currentTimeMillis() / 86400000L;
    if (looking || !Updater.possible() || p.getLong("looked", 0) == day || !Updater.online(c)) return;
    looking = true;
    Updater.check(
        c,
        (found, bad) -> {
          looking = false;
          if (bad != null) return;
          p.edit().putLong("looked", day).apply();
          fresh = found;
          then.run();
        });
  }

  public static void renew(Kit k) {
    Kit.Sheet s = k.sheet(T.s("Update {0}", NAME));
    TextView say = s.say(T.s("Searching…"));
    s.show();
    Updater.check(
        k.a,
        (found, bad) -> {
          if (!s.on()) return;
          if (bad == null) fresh = found;
          if (found == null) {
            say.setText(bad != null ? bad : T.s("You already have the newest version."));
            s.fit();
            return;
          }
          say.setText(T.s("There is a new version: {0} ({1}), {2} MB. Your comics, drawings and pages stay as they are.", found.name, found.build, Math.max(1, found.size >> 20)));
          TextView[] go = new TextView[1];
          go[0] = s.stay(T.s("Download and install"), null, Kit.MAIN, () -> {
            go[0].setEnabled(false);
            Updater.bring(k.a, found, new Updater.Coming() {
              public void percent(int n) {
                go[0].setText(T.s("Downloading   ·   {0}%", n));
              }

              public void ready(File apk, String trouble) {
                if (k.a.isFinishing()) return;
                go[0].setEnabled(true);
                go[0].setText(T.s("Download and install"));
                if (trouble != null) {
                  say.setText(trouble);
                  s.fit();
                  return;
                }
                s.close();
                try {
                  Updater.install(k.a, apk);
                } catch (RuntimeException e) {
                  k.toast(T.s("Open the file in the Download/CloudPanels folder to install."));
                }
              }
            });
          });
          s.say(T.s("Android asks before installing. Tap “{0}”.", Quick.word(k.a, "com.android.packageinstaller", "install", T.s("Install"))));
          s.fit();
        });
  }

  // ---- When something goes wrong ----------------------------------------------------------------

  public static void maintenance(Kit k) {
    Kit.Sheet s = k.sheet(T.s("Maintenance"));
    s.say(NAME + " " + version(k.a) + "   ·   Android " + Build.VERSION.RELEASE + "   ·   " + Build.MODEL);
    final LinearLayout numbers = k.put(s.body, k.col());
    k.put(numbers, k.text(T.s("Checking the tablet and the card…"), 13.5f, Ink.MUTED));
    final Handler main = new Handler(Looper.getMainLooper());
    new Thread("numeros") {
      public void run() {
        final List<String[]> lines = Health.lines(k.a);
        main.post(() -> {
          if (!s.on()) return;
          numbers.removeAllViews();
          for (String[] l : lines) {
            LinearLayout r = k.pad(k.row(), 0, 4);
            k.add(r, k.text(l[0], 13.5f, Ink.MUTED), 0, -2, 1);
            k.gap(r, 10);
            k.add(r, k.strong(l[1], 13.5f, Ink.TEXT), -2, -2);
            k.put(numbers, r);
          }
          s.fit();
        });
      }
    }.start();
    TextView net = s.say("");
    net.setVisibility(View.GONE);
    s.stay(T.s("Test the connections"), "wifi", Kit.SECOND, () -> {
      net.setVisibility(View.VISIBLE);
      net.setText(T.s("Testing…"));
      s.fit();
      Health.connections(k.a, (mega, conta) -> {
        if (!s.on()) return;
        net.setText(T.s("MEGA: {0}\niPad account: {1}", mega, conta));
        s.fit();
      });
    });
    if (Health.fall(k.a) != null) s.go(T.s("See why it closed by itself"), "info", Kit.SECOND, () -> fell(k));
    if (Games.fall(k.a) != null) s.go(T.s("See why a game closed by itself"), "pad", Kit.SECOND, () -> show(k, T.s("Why the game closed"), Games.fall(k.a), () -> Games.forget(k.a)));
    if (Health.stopped(k.a) != null) s.go(T.s("See where the screen froze"), "info", Kit.SECOND, () -> stopped(k));
    s.go(T.s("Clear what was kept for fast opening"), "trash", Kit.SECOND, () -> {
      work.execute(() -> {
        Health.clean(k.a);
        main.post(() -> k.toast(T.s("Clean. The comics saved on the card stay.")));
      });
    });
    s.go(T.s("Android settings"), "tablet", Kit.SECOND, () -> Quick.system(k, Settings.ACTION_SETTINGS));
    s.go(T.s("Choose the home screen"), "home", Kit.SECOND, () -> Quick.system(k, "android.settings.HOME_SETTINGS"));
    s.go(T.s("Android screen lock"), "lock", Kit.SECOND, () -> Quick.system(k, "android.app.action.SET_NEW_PASSWORD"));
    s.say(T.s("This screen can be shown to someone else: it has no titles, folders or links."));
    s.show();
  }

  /** Where in the code it stopped, to be shown to who takes care of the app. */
  public static void fell(Kit k) {
    show(k, T.s("Why it closed"), Health.fall(k.a), () -> Health.forget(k.a));
  }

  public static void stopped(Kit k) {
    show(k, T.s("Where the screen froze"), Health.stopped(k.a), () -> Health.restart(k.a));
  }

  private static void show(Kit k, String title, String what, Runnable forget) {
    if (what == null) return;
    Kit.Sheet s = k.sheet(title).wide(640);
    s.say(T.s("Take a photo of this screen with your phone and show it to whoever looks after the app. No titles, folders or links appear here."));
    TextView t = s.say(what);
    t.setTypeface(Typeface.MONOSPACE);
    t.setTextSize(11);
    t.setTextColor(Ink.TEXT);
    s.go(T.s("Send by Bluetooth or email"), "upload", Kit.SECOND, () -> {
      try {
        k.a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, NAME).putExtra(Intent.EXTRA_TEXT, what), T.s("Share")));
      } catch (RuntimeException e) {
        k.toast(T.s("No app to send with. Take a photo of the screen."));
      }
    });
    s.go(T.s("Look for a new version"), "sync", Kit.SECOND, () -> renew(k));
    s.go(T.s("Delete this record"), "trash", Kit.SECOND, () -> {
      forget.run();
      k.toast(T.s("Deleted"));
    });
    s.show();
  }
}
