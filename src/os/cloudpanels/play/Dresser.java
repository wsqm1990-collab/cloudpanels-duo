package os.cloudpanels.play;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;
import os.cloudpanels.reader.Posters;

/** Where he sees how the search for the covers goes, and where he changes the one of a game. */
final class Dresser {
  static final int PICTURE = 71;
  private static final int MOST = 9;
  private final Arcade a;
  private final Kit k;
  private final Games games;
  private final Faces faces;
  /** The game that waits for a picture of the tablet. */
  private String waits;

  Dresser(Arcade a, Kit k, Games games) {
    this.a = a;
    this.k = k;
    this.games = games;
    faces = Faces.of(a);
  }

  // ---- All of them ----------------------------------------------------------------------------------------------

  void all() {
    Kit.Sheet s = k.sheet(T.s("Covers of the games"));
    TextView how = s.say(how());
    Runnable go = () -> {
      faces.look(games.all(), true);
      how.setText(how());
      if (!faces.busy) k.toast(T.s("There is no other cover to look for."));
    };
    s.stay(T.s("Look for them now"), "search", Kit.MAIN, () -> {
      if (!Posters.online(a)) k.toast(T.s("Connect to the Wi-Fi first."));
      else if (Posters.ready(a)) go.run();
      else k.confirm(T.s("Use mobile data?"), T.s("The tablet is not on Wi-Fi. Each cover has up to 1 MB."), T.s("Use it"), go);
    });
    k.gap(s.body, 14);
    LinearLayout c = k.card();
    k.setting(c, null, T.s("Look for the real covers"), T.s("Each new game is recognized by its file, and its cover comes once, over Wi-Fi."), k.flip(T.s("Look for the real covers"), faces.on(), yes -> {
      faces.on(yes);
      if (yes) faces.look(games.all(), false);
    }));
    k.put(s.body, c);
    k.gap(s.body, 4);
    s.say(T.s("They come from libretro-thumbnails, a public collection kept by volunteers. Only the name of the cover leaves the tablet. If one comes wrong, hold the game and tap Change the cover."));
    s.go(T.s("OK"), null, Kit.SECOND, () -> {});
    s.show();
    how.postDelayed(new Runnable() {
      public void run() {
        if (!s.on()) return;
        String t = how();
        if (!t.contentEquals(how.getText())) {
          how.setText(t);
          s.fit();
        }
        how.postDelayed(this, 500);
      }
    }, 500);
  }

  private String how() {
    if (faces.busy) return faces.how();
    String s = T.s("Real covers on the shelf: {0} of {1}.", faces.many(games.all()), games.all().size());
    return faces.trouble == null ? s : s + "\n" + T.s("The collection did not answer now. Try again later.");
  }

  // ---- One of them -------------------------------------------------------------------------------------------------

  /** words: what he looks for. Null: what the file of the game says. */
  void one(Game g, String words) {
    Kit.Sheet s = k.sheet(T.s("Change the cover")).wide(592);
    s.say(words == null ? g.title : T.s("Searching for “{0}”", words));
    LinearLayout grid = k.put(s.body, k.col());
    TextView wait = k.text(Posters.online(a) ? T.s("Looking for the covers…") : T.s("Connect to the Wi-Fi to see the covers of the collection."), 14.5f, Ink.MUTED);
    k.put(grid, wait);
    k.gap(s.body, 6);
    s.go(T.s("Look by another name"), "search", Kit.SECOND, () -> k.ask(T.s("Look by another name"), T.s("Name of the game"), words == null ? g.title : words, T.s("Search"), n -> one(g, n)));
    s.go(T.s("A picture of the tablet"), "image", Kit.SECOND, () -> pick(g));
    s.go(T.s("The opening screen of the game"), "screen", Kit.SECOND, () -> faces.screen(g));
    s.go(T.s("Let the app choose"), "again", Kit.SECOND, () -> {
      if (!faces.here(g) && !Posters.online(a)) {
        k.toast(T.s("Connect to the Wi-Fi first."));
        return;
      }
      faces.again(g);
      games.save();
    });
    s.show();
    if (Posters.online(a)) faces.like(g, words, MOST, l -> {
      if (!s.on()) return;
      grid.removeAllViews();
      if (l.isEmpty()) k.put(grid, k.text(T.s("The collection has no cover with this name. Try another one, shorter, in English or as it is written on the box."), 14.5f, Ink.MUTED));
      else fill(grid, g, l, s);
      s.fit();
    });
  }

  private void fill(LinearLayout grid, Game g, List<String> l, Kit.Sheet s) {
    int across = k.width() < 420 ? 2 : 3;
    LinearLayout r = null;
    for (int i = 0; i < l.size(); i++) {
      if (i % across == 0) {
        if (r != null) k.gap(grid, 10);
        k.put(grid, r = k.row());
      } else k.gap(r, 10);
      k.add(r, new Card(g, l.get(i), s), 0, -2, 1);
    }
    for (int i = l.size(); i % across != 0; i++) {
      k.gap(r, 10);
      k.add(r, new Space(a), 0, 1, 1);
    }
    k.gap(grid, 8);
  }

  /** One of the covers there are, whole, and what tells it from the others. */
  private final class Card extends LinearLayout {
    private Bitmap b;

    Card(Game g, String place, Kit.Sheet s) {
      super(a);
      setOrientation(VERTICAL);
      boolean now = place.equals(faces.now(g));
      setBackground(Ink.touch(k.density, now ? Ink.alpha(Ink.LIME, .12f) : Ink.RAISED, 12, now ? Ink.alpha(Ink.LIME, .5f) : 0xff2c3a4b));
      k.pad(this, 8, 8, 8, 9);
      String name = place.substring(place.indexOf('/') + 1);
      Front f = new Front();
      k.add(this, f, -1, 168);
      k.gap(this, 7);
      TextView t = k.most(k.text(name.replace('_', '&'), 12, 0xffd7e0ea), 3);
      t.setGravity(Gravity.CENTER);
      t.setMinLines(2);
      k.put(this, t);
      setContentDescription(name.replace('_', '&'));
      k.act(this, () -> {
        if (b == null) {
          if (f.none) k.toast(T.s("This picture did not open."));
          return;
        }
        faces.choose(g, place, b);
        s.close();
      });
      faces.see(place, x -> {
        b = x;
        f.show(x);
      });
    }
  }

  /** A picture that shows all of itself, however its shape. */
  private final class Front extends View {
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private Bitmap b;
    private boolean none;

    Front() {
      super(a);
    }

    void show(Bitmap x) {
      b = x;
      none = x == null;
      invalidate();
    }

    protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight();
      if (b == null) {
        p.setColor(0xff101924);
        r.set(w * .2f, h * .08f, w * .8f, h * .92f);
        c.drawRoundRect(r, k.dp(5), k.dp(5), p);
        Ink.Glyph g = k.glyph(none ? "close" : "image", 24, Ink.DIM);
        c.save();
        c.translate(w / 2f - k.dp(12), h / 2f - k.dp(12));
        g.draw(c);
        c.restore();
        return;
      }
      float s = Math.min((float) w / b.getWidth(), (float) h / b.getHeight()), bw = b.getWidth() * s, bh = b.getHeight() * s;
      r.set((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2);
      p.setColor(0xff000000);
      c.drawBitmap(b, null, r, p);
    }
  }

  // ---- One of his ----------------------------------------------------------------------------------------------------------

  private void pick(Game g) {
    waits = g.id;
    for (String act : new String[] {Intent.ACTION_GET_CONTENT, Intent.ACTION_OPEN_DOCUMENT})
      try {
        a.startActivityForResult(new Intent(act).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICTURE);
        return;
      } catch (RuntimeException refused) {
        android.util.Log.w("duo", "capa", refused);
      }
    k.toast(T.s("This part is not in the app."));
  }

  /** True: it was for here. */
  boolean came(int what, int result, Intent i) {
    if (what != PICTURE) return false;
    Game g = waits == null ? null : games.get(waits);
    Uri from = result == Activity.RESULT_OK && i != null ? i.getData() : null;
    if (g == null || from == null) return true;
    games.disk.execute(() -> {
      Bitmap b = null;
      try (InputStream in = a.getContentResolver().openInputStream(from)) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] x = new byte[1 << 15];
        for (int n; (n = in.read(x)) > 0 && o.size() < 30 << 20; ) o.write(x, 0, n);
        b = Faces.open(o.toByteArray(), 900);
      } catch (IOException | RuntimeException | OutOfMemoryError e) {
        android.util.Log.w("duo", "capa", e);
      }
      Bitmap got = b;
      games.main.post(() -> {
        if (got == null) k.toast(T.s("This picture did not open."));
        else faces.own(g, got);
      });
    });
    return true;
  }

  /** Kept while Android puts this screen away. */
  String waits() {
    return waits;
  }

  void waits(String id) {
    waits = id;
  }
}
