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
      k.toast("Aperte o botão de início do tablet para escolher a tela.");
    }
  }

  /** Says what will be asked before it is asked. */
  public static void settle(Kit k) {
    Kit.Sheet s = k.sheet("Usar como sistema do tablet");
    s.say("O tablet liga e já entra no " + NAME + ". O botão de início também volta para cá, de qualquer lugar.");
    s.say("O Android vai perguntar qual tela usar. Escolha " + NAME + " e depois Sempre.");
    s.say("O início da Samsung continua no tablet. Para voltar a ele, abra Ajustes e toque em Voltar ao início da Samsung.");
    s.go("Continuar", null, Kit.MAIN, () -> home(k, true));
    s.go("Agora não", null, Kit.GHOST, () -> {});
    s.show();
  }

  public static void leave(Kit k) {
    k.confirm(
        "Voltar ao início da Samsung?",
        "Suas HQs, desenhos e anotações continuam como estão. O " + NAME + " passa a abrir pelo ícone dele.",
        "Voltar",
        () -> home(k, false));
  }

  // ---- The reading shared with the iPad ----------------------------------------------------

  public static void account(Kit k, Runnable changed) {
    Together t = Together.of(k.a);
    Kit.Sheet s = k.sheet("Ler junto com o iPad");
    if (!t.on()) {
      s.say("Entre com o e-mail e a senha da sincronização do CloudPanels, os mesmos do iPad. A HQ que você parar em um aparelho abre no outro na mesma página.");
      s.guarded();
      EditText mail = k.field("E-mail", t.email(), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 120);
      EditText pass = k.secret("Senha");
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
              say.setText("Preencha o e-mail e a senha.");
              s.fit();
              return;
            }
            say.setText("");
            go[0].setEnabled(false);
            go[0].setText("Entrando…");
            t.signIn(
                mail.getText().toString(),
                pass.getText().toString(),
                bad -> {
                  if (k.a.isFinishing() || !s.on()) return;
                  go[0].setEnabled(true);
                  go[0].setText("Entrar");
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
      go[0] = s.stay("Entrar", null, Kit.MAIN, enter);
      s.say("A senha não fica guardada no tablet. O CloudPanels do iPad não é alterado.");
      s.show();
      return;
    }
    s.say(t.email() + "\n" + t.state());
    s.go("Atualizar agora", "sync", Kit.MAIN, () -> {
      t.soon(0);
      k.toast("Atualizando…");
    });
    k.gap(s.body, 14);
    k.setting(s.body, null, "Levar para o iPad o que eu leio aqui", "Só a página de cada HQ é enviada.", k.flip("Levar para o iPad", t.gives(), t::gives));
    k.gap(s.body, 6);
    s.go("Sair da conta neste tablet", null, Kit.SECOND, () ->
        k.confirm("Sair da conta?", "Este tablet para de acompanhar o iPad. Nada é apagado, aqui nem lá.", "Sair", () ->
            t.signOut(() -> {
              if (changed != null) changed.run();
              k.toast("Conta desligada neste tablet");
            })));
    s.show();
  }

  private static void share(Kit k) {
    Together t = Together.of(k.a);
    Kit.Sheet s = k.sheet("Pronto");
    s.say("As páginas em que você parou no iPad já valem aqui.");
    s.say("Quer que o que você ler aqui também apareça no iPad? Só a página de cada HQ é enviada: suas coleções e o resto ficam como estão.");
    s.go("Sim, nos dois sentidos", null, Kit.MAIN, () -> {
      t.gives(true);
      k.toast("Tablet e iPad na mesma página");
    });
    s.go("Só trazer do iPad para cá", null, Kit.SECOND, () -> t.gives(false));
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
    Kit.Sheet s = k.sheet("Atualizar o " + NAME);
    TextView say = s.say("Procurando…");
    s.show();
    Updater.check(
        k.a,
        (found, bad) -> {
          if (!s.on()) return;
          if (bad == null) fresh = found;
          if (found == null) {
            say.setText(bad != null ? bad : "Você já está na versão mais nova.");
            s.fit();
            return;
          }
          say.setText("Há uma versão nova: " + found.name + " (" + found.build + "), com " + Math.max(1, found.size >> 20) + " MB. Suas HQs, desenhos e páginas continuam como estão.");
          TextView[] go = new TextView[1];
          go[0] = s.stay("Baixar e instalar", null, Kit.MAIN, () -> {
            go[0].setEnabled(false);
            Updater.bring(k.a, found, new Updater.Coming() {
              public void percent(int n) {
                go[0].setText("Baixando   ·   " + n + "%");
              }

              public void ready(File apk, String trouble) {
                if (k.a.isFinishing()) return;
                go[0].setEnabled(true);
                go[0].setText("Baixar e instalar");
                if (trouble != null) {
                  say.setText(trouble);
                  s.fit();
                  return;
                }
                s.close();
                try {
                  Updater.install(k.a, apk);
                } catch (RuntimeException e) {
                  k.toast("Abra o arquivo na pasta Download/CloudPanels para instalar.");
                }
              }
            });
          });
          s.say("O Android pergunta antes de instalar. Toque em Instalar.");
          s.fit();
        });
  }

  // ---- When something goes wrong ----------------------------------------------------------------

  public static void maintenance(Kit k) {
    Kit.Sheet s = k.sheet("Manutenção");
    s.say(NAME + " " + version(k.a) + "   ·   Android " + Build.VERSION.RELEASE + "   ·   " + Build.MODEL);
    final LinearLayout numbers = k.put(s.body, k.col());
    k.put(numbers, k.text("Olhando o tablet e o cartão…", 13.5f, Ink.MUTED));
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
    s.stay("Testar as conexões", "wifi", Kit.SECOND, () -> {
      net.setVisibility(View.VISIBLE);
      net.setText("Testando…");
      s.fit();
      Health.connections(k.a, (mega, conta) -> {
        if (!s.on()) return;
        net.setText("MEGA: " + mega + "\nConta do iPad: " + conta);
        s.fit();
      });
    });
    if (Health.fall(k.a) != null) s.go("Ver por que fechou sozinho", "info", Kit.SECOND, () -> fell(k));
    if (Health.stopped(k.a) != null) s.go("Ver onde a tela travou", "info", Kit.SECOND, () -> stopped(k));
    s.go("Limpar o que foi guardado para abrir rápido", "trash", Kit.SECOND, () -> {
      work.execute(() -> {
        Health.clean(k.a);
        main.post(() -> k.toast("Limpo. As HQs salvas no cartão continuam."));
      });
    });
    s.go("Configurações do Android", "tablet", Kit.SECOND, () -> Quick.system(k, Settings.ACTION_SETTINGS));
    s.go("Escolher tela inicial", "home", Kit.SECOND, () -> Quick.system(k, "android.settings.HOME_SETTINGS"));
    s.go("Bloqueio de tela do Android", "lock", Kit.SECOND, () -> Quick.system(k, "android.app.action.SET_NEW_PASSWORD"));
    s.say("Esta tela pode ser mostrada a outra pessoa: nela não aparecem títulos, pastas nem links.");
    s.show();
  }

  /** Where in the code it stopped, to be shown to who takes care of the app. */
  public static void fell(Kit k) {
    show(k, "Por que fechou", Health.fall(k.a), () -> Health.forget(k.a));
  }

  public static void stopped(Kit k) {
    show(k, "Onde a tela travou", Health.stopped(k.a), () -> Health.restart(k.a));
  }

  private static void show(Kit k, String title, String what, Runnable forget) {
    if (what == null) return;
    Kit.Sheet s = k.sheet(title).wide(640);
    s.say("Tire uma foto desta tela com o celular e mostre a quem cuida do app. Aqui não aparecem títulos, pastas nem links.");
    TextView t = s.say(what);
    t.setTypeface(Typeface.MONOSPACE);
    t.setTextSize(11);
    t.setTextColor(Ink.TEXT);
    s.go("Enviar por Bluetooth ou e-mail", "upload", Kit.SECOND, () -> {
      try {
        k.a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, NAME).putExtra(Intent.EXTRA_TEXT, what), "Enviar"));
      } catch (RuntimeException e) {
        k.toast("Nenhum app para enviar. Tire uma foto da tela.");
      }
    });
    s.go("Procurar versão nova", "sync", Kit.SECOND, () -> renew(k));
    s.go("Apagar este registro", "trash", Kit.SECOND, () -> {
      forget.run();
      k.toast("Apagado");
    });
    s.show();
  }
}
