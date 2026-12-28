package os.cloudpanels.cloude;

import android.bluetooth.BluetoothAdapter;
import android.content.*;
import android.media.AudioManager;
import android.os.Handler;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

/** What one reaches for all the time: networks, light and sound, over any screen. */
public final class Quick {
  private Quick() {}

  static void system(Kit k, String what) {
    try {
      k.a.startActivity(new Intent(what));
    } catch (RuntimeException e) {
      k.toast("O Android deste aparelho não tem essa tela.");
    }
  }

  // ---- The panel -------------------------------------------------------------------

  /** settings: null where the panel is opened from the settings themselves. */
  public static Kit.Sheet panel(Kit k, Runnable settings) {
    Kit.Sheet s = k.sheet("Painel rápido");
    LinearLayout tiles = k.row();
    boolean wifi = Radio.on(k.a);
    String net = Radio.name(k.a);
    tile(k, tiles, wifi ? "wifi" : "nowifi", net.isEmpty() ? "Wi-Fi" : net, wifi, () -> {
      s.close();
      networks(k);
    });
    k.gap(tiles, 10);
    BluetoothAdapter blue = blue();
    boolean on = blue != null && blue.isEnabled();
    tile(k, tiles, "link", "Bluetooth", on, () -> {
      s.close();
      if (blue(!on)) k.toast(on ? "Bluetooth desligado" : "Bluetooth ligado");
      else system(k, Settings.ACTION_BLUETOOTH_SETTINGS);
    });
    k.gap(tiles, 10);
    boolean turns = Light.turns(k.a);
    tile(k, tiles, "rotate", "Girar tela", turns, () -> {
      s.close();
      if (Light.turns(k.a, !turns)) k.toast(turns ? "A tela fica como está" : "A tela gira com o tablet");
    });
    if (Gate.on()) {
      k.gap(tiles, 10);
      tile(k, tiles, "lock", "Trancar", false, () -> {
        s.close();
        new Handler().postDelayed(Gate::now, 120);
      });
    }
    if (settings != null) {
      k.gap(tiles, 10);
      tile(k, tiles, "settings", "Ajustes", false, () -> {
        s.close();
        settings.run();
      });
    }
    k.put(s.body, tiles);
    k.gap(s.body, 14);
    light(k, s.body);
    sound(k, s.body);
    return s.show();
  }

  private static void tile(Kit k, LinearLayout row, String icon, String name, boolean on, Runnable r) {
    k.add(row, square(k, icon, name, on, r), 0, 92, 1);
  }

  /** A button with an icon over its name. */
  static LinearLayout square(Kit k, String icon, String name, boolean on, Runnable r) {
    LinearLayout l = k.col();
    l.setGravity(Gravity.CENTER);
    int ink = on ? Ink.ONLIME : 0xffc3cfdc;
    l.setBackground(Ink.touch(k.density, on ? Ink.LIME : Ink.RAISED, 16, 0));
    ImageView i = new ImageView(k.a);
    i.setImageDrawable(k.glyph(icon, 25, ink));
    k.add(l, i, 28, 28);
    k.gap(l, 8);
    TextView t = k.one(on ? k.strong(name, 13.5f, ink) : k.text(name, 13.5f, ink));
    t.setGravity(Gravity.CENTER);
    k.pad(t, 6, 0);
    k.add(l, t, -1, -2);
    l.setContentDescription(name);
    k.act(l, r);
    return l;
  }

  private static LinearLayout level(Kit k, LinearLayout into, String icon, String name) {
    LinearLayout r = k.row();
    ImageView v = new ImageView(k.a);
    v.setImageDrawable(k.glyph(icon, 21, Ink.MUTED));
    k.add(r, v, 24, 24);
    k.gap(r, 10);
    TextView t = k.text(name, 14.5f, Ink.TEXT);
    k.add(r, t, 92, -2);
    k.put(into, r);
    return r;
  }

  static void light(Kit k, LinearLayout into) {
    LinearLayout r = level(k, into, "sun", "Brilho");
    k.add(r, k.slider("Brilho", 0, 100, Light.get(k.a), (v, done) -> Light.set(k.a, v, done)), 0, 46, 1);
    r = level(k, into, "moon", "Luz quente");
    k.add(r, k.slider("Luz quente", 0, 100, Light.warmth(k.a), (v, done) -> Light.warmth(k.a, v)), 0, 46, 1);
  }

  static void sound(Kit k, LinearLayout into) {
    AudioManager m = (AudioManager) k.a.getSystemService(Context.AUDIO_SERVICE);
    LinearLayout r = level(k, into, "sound", "Som");
    k.add(
        r,
        k.slider(
            "Som",
            0,
            m.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
            m.getStreamVolume(AudioManager.STREAM_MUSIC),
            (v, done) -> m.setStreamVolume(AudioManager.STREAM_MUSIC, v, done ? AudioManager.FLAG_PLAY_SOUND : 0)),
        0,
        46,
        1);
  }

  static BluetoothAdapter blue() {
    try {
      return BluetoothAdapter.getDefaultAdapter();
    } catch (RuntimeException e) {
      return null;
    }
  }

  static boolean blue(boolean yes) {
    try {
      BluetoothAdapter b = blue();
      return b != null && (yes ? b.enable() : b.disable());
    } catch (RuntimeException e) {
      return false;
    }
  }

  // ---- The networks ------------------------------------------------------------------

  public static void networks(Kit k) {
    if (!Radio.mine()) {
      system(k, Settings.ACTION_WIFI_SETTINGS);
      return;
    }
    new Networks(k);
  }

  private static final class Networks extends BroadcastReceiver {
    private final Kit k;
    private final Kit.Sheet s;
    private final LinearLayout list;
    private final TextView say;
    private final Handler later = new Handler();
    private Kit.Flip flip;
    private String going = "", wrong = "";
    private int shown;

    Networks(Kit k) {
      this.k = k;
      s = k.sheet("Wi-Fi");
      LinearLayout top = k.row();
      say = k.text("", 14.5f, Ink.MUTED);
      k.add(top, say, 0, -2, 1);
      flip = k.flip("Wi-Fi", Radio.on(k.a), yes -> {
        if (!Radio.turn(k.a, yes)) {
          flip.set(Radio.on(k.a));
          wrong = "O Wi-Fi não respondeu por aqui. Use a tela do Android, abaixo.";
        } else wrong = "";
        draw();
      });
      top.addView(flip);
      k.put(s.body, top);
      k.gap(s.body, 8);
      list = k.col();
      k.put(s.body, list);
      k.gap(s.body, 6);
      s.stay("Abrir o Wi-Fi do Android", null, Kit.GHOST, () -> {
        s.close();
        system(k, Settings.ACTION_WIFI_SETTINGS);
      }).setTextColor(Ink.MUTED);
      k.a.registerReceiver(this, Radio.news());
      s.onClose = () -> {
        later.removeCallbacksAndMessages(null);
        k.a.unregisterReceiver(this);
      };
      draw();
      s.show();
      look();
    }

    private void look() {
      if (Radio.on(k.a)) Radio.look(k.a);
      later.postDelayed(this::look, 12000);
    }

    public void onReceive(Context c, Intent i) {
      if (!going.isEmpty() && Radio.refused(i)) {
        for (Radio.Spot x : Radio.around(c)) if (x.name.equals(going)) Radio.forget(c, x);
        wrong = "A senha de " + going + " não foi aceita. Toque na rede para tentar de novo.";
        going = "";
      }
      if (!going.isEmpty() && going.equals(Radio.name(c))) {
        k.toast("Conectado a " + going);
        going = "";
      }
      later.removeCallbacks(this::draw);
      draw();
    }

    private void draw() {
      boolean on = Radio.on(k.a);
      flip.set(on);
      list.removeAllViews();
      List<Radio.Spot> all = on ? Radio.around(k.a) : new ArrayList<Radio.Spot>();
      say.setText(
          !wrong.isEmpty() ? wrong
              : !on ? "Desligado"
              : !going.isEmpty() ? "Conectando a " + going + "…"
              : all.isEmpty() ? "Procurando redes…" : "Toque numa rede para conectar.");
      say.setTextColor(wrong.isEmpty() ? Ink.MUTED : Ink.WARM);
      for (Radio.Spot x : all) {
        LinearLayout r = k.pad(k.row(), 10, 0);
        r.setMinimumHeight(k.dp(56));
        r.setBackground(Ink.touch(k.density, x.on ? 0x1fc5ef62 : 0x00101010, 11, 0));
        k.add(r, new Waves(k, x.level, x.on), 26, 26);
        k.gap(r, 13);
        LinearLayout copy = k.col();
        k.put(copy, k.one(k.strong(x.name, 15.5f, x.on ? Ink.LIME : Ink.TEXT)));
        String how = x.on ? "Conectado" : x.name.equals(going) ? "Conectando…" : x.known ? "Salva neste tablet" : x.locked ? "Pede senha" : "Aberta";
        k.put(copy, k.text(how, 12.5f, Ink.MUTED));
        k.add(r, copy, 0, -2, 1);
        if (x.locked && !x.on) {
          ImageView lock = new ImageView(k.a);
          lock.setImageDrawable(k.glyph("lock", 17, Ink.DIM));
          k.add(r, lock, 20, 20);
        }
        r.setContentDescription(x.name + ". " + how);
        k.act(r, () -> chosen(x));
        k.put(list, r);
        k.gap(list, 3);
      }
      if (shown != all.size()) {
        shown = all.size();
        if (s.on()) s.fit();
      }
    }

    private void chosen(Radio.Spot x) {
      wrong = "";
      if (x.on) {
        Kit.Sheet o = k.sheet(x.name);
        o.say("O tablet está nesta rede.");
        o.go("Esquecer esta rede", "trash", Kit.DANGER, () -> {
          Radio.forget(k.a, x);
          draw();
        });
        o.show();
      } else if (x.hard) system(k, Settings.ACTION_WIFI_SETTINGS);
      else if (x.known) {
        Kit.Sheet o = k.sheet(x.name);
        o.go("Conectar", "wifi", Kit.MAIN, () -> join(x, null));
        o.go("Digitar a senha outra vez", "edit", Kit.SECOND, () -> password(x));
        o.go("Esquecer esta rede", "trash", Kit.DANGER, () -> {
          Radio.forget(k.a, x);
          draw();
        });
        o.show();
      } else if (x.locked) password(x);
      else join(x, null);
    }

    private void password(Radio.Spot x) {
      Kit.Sheet p = k.sheet(x.name).guarded();
      p.say("Digite a senha desta rede. Ela fica guardada só no Android do tablet.");
      EditText v = k.secret("Senha do Wi-Fi");
      k.put(p.body, v);
      LinearLayout see = k.row();
      k.add(see, k.text("Mostrar a senha", 14.5f, Ink.MUTED), 0, -2, 1);
      see.addView(k.flip("Mostrar a senha", false, yes -> {
        v.setInputType(android.text.InputType.TYPE_CLASS_TEXT | (yes ? android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD : android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD));
        v.setTypeface(k.regular);
        v.setSelection(v.length());
      }));
      k.gap(p.body, 6);
      k.put(p.body, see);
      Runnable go = () -> {
        String s = v.getText().toString();
        if (s.length() < (x.kind.contains("WPA") ? 8 : 5)) {
          v.setError(x.kind.contains("WPA") ? "A senha tem pelo menos 8 letras ou números" : "Senha curta demais");
          return;
        }
        v.setText("");
        p.close();
        join(x, s);
      };
      k.enter(v, go);
      p.stay("Conectar", "wifi", Kit.MAIN, go);
      p.show();
      k.keyboard(v);
    }

    private void join(Radio.Spot x, String password) {
      going = x.name;
      if (!Radio.join(k.a, x, password)) {
        going = "";
        wrong = "O tablet não conseguiu guardar esta rede.";
      }
      draw();
      later.postDelayed(() -> {
        if (!x.name.equals(going)) return;
        going = "";
        wrong = "A rede " + x.name + " não respondeu. Chegue mais perto e tente de novo.";
        draw();
      }, 30000);
    }
  }

  /** How strong a network is. */
  private static final class Waves extends View {
    private final Ink.Glyph all;
    private final android.graphics.Paint p = new android.graphics.Paint(1);
    private final int level;
    private final boolean on;

    Waves(Kit k, int level, boolean on) {
      super(k.a);
      all = k.glyph("wifi", 24, 0xff3b495b);
      this.level = level;
      this.on = on;
    }

    protected void onDraw(android.graphics.Canvas c) {
      all.setBounds(0, 0, getWidth(), getHeight());
      float h = getHeight(), top = h * (level >= 3 ? 0 : level == 2 ? .42f : level == 1 ? .6f : .74f);
      all.tint(0xff3b495b);
      all.draw(c);
      c.save();
      c.clipRect(0, top, getWidth(), h);
      all.tint(on ? Ink.LIME : 0xffd6dee8);
      all.draw(c);
      c.restore();
    }
  }
}
