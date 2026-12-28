package os.cloudpanels.cloude;

import android.view.*;
import android.widget.*;

/** The languages of the app. The first time, before anything else; after that, in the settings. */
final class Tongue {
  /** "Choose your language", for who does not read English yet. */
  private static final String[] ASK = {
    "Choose your language", "Escolha o seu idioma", "Elige tu idioma", "Choisissez votre langue", "Scegli la tua lingua", "Wähle deine Sprache"
  };

  private Tongue() {}

  /** The whole screen of the first time. then: English was chosen, and there is nothing to open again. */
  static View first(Kit k, Runnable then) {
    boolean land = k.land(), narrow = k.width() < 420;
    LinearLayout all = land ? k.row() : k.col();
    k.pad(all, narrow ? 18 : 34, narrow ? 18 : 30);
    LinearLayout about = k.col(), list = k.col();
    if (!land) k.gap(about, k.height() > 860 ? 34 : 8);
    ImageView sign = new ImageView(k.a);
    sign.setImageDrawable(k.glyph("globe", 34, Ink.LIME));
    sign.setScaleType(ImageView.ScaleType.CENTER);
    k.add(about, sign, 44, 44);
    k.gap(about, 14);
    k.put(about, k.title(ASK[0], narrow ? 26 : 32));
    k.gap(about, 8);
    TextView also = k.text(ASK[1] + "  ·  " + ASK[2] + "\n" + ASK[3] + "  ·  " + ASK[4] + "\n" + ASK[5], 13.5f, Ink.MUTED);
    also.setLineSpacing(0, 1.35f);
    k.put(about, also);
    for (int i = 0; i < T.CODES.length; i++) {
      String code = T.CODES[i];
      k.add(list, k.button(T.NAMES[i], null, i == 0 ? Kit.MAIN : Kit.SECOND, () -> {
        T.choose(k.a, code);
        if (code.equals(T.code())) then.run();
        else again(k, "");
      }), Kit.FILL, 56);
      k.gap(list, 9);
    }
    TextView later = k.text("You can change it later in Settings.", 13, Ink.DIM);
    later.setGravity(Gravity.CENTER);
    k.gap(list, 4);
    k.put(list, later);
    if (land) {
      about.setGravity(Gravity.CENTER_VERTICAL);
      k.add(all, about, 0, Kit.FILL, 1);
      k.gap(all, 28);
      ScrollView s = new ScrollView(k.a);
      s.setVerticalScrollBarEnabled(false);
      s.addView(list);
      k.add(all, s, 0, Kit.FILL, 1);
    } else {
      k.put(all, about);
      k.gap(all, 26);
      ScrollView s = new ScrollView(k.a);
      s.setVerticalScrollBarEnabled(false);
      s.addView(list);
      k.add(all, s, Kit.FILL, 0, 1);
    }
    return all;
  }

  /** In the settings. */
  static void choose(Kit k) {
    int on = java.util.Arrays.asList(T.CODES).indexOf(T.code());
    k.choose(T.s("Language"), java.util.Arrays.asList(T.NAMES), on, n -> {
      if (n == on) return;
      T.choose(k.a, T.CODES[n]);
      again(k, "ajustes");
    });
  }

  private static void again(Kit k, String where) {
    k.closeAll();
    FrameLayout wait = new FrameLayout(k.a);
    wait.setBackgroundColor(0xff0a1018);
    wait.setClickable(true);
    k.a.addContentView(wait, new ViewGroup.LayoutParams(-1, -1));
    Again.go(k.a, where);
  }
}
