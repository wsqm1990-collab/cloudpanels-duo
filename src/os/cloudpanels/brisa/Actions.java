package os.cloudpanels.brisa;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** What is not drawing: bringing things in, the sheet itself, sending it out, its film, and the settings. */
final class Actions {
  private static final String[] PAGES = {T.s("Add"), T.s("Canvas"), T.s("Share"), T.s("Film"), T.s("Settings"), T.s("Help")};
  private static int page;
  private final Atelier a;
  private final Kit k;
  private final Work d;
  private Panel w;
  private LinearLayout in;

  Actions(Atelier a) {
    this.a = a;
    k = a.k;
    d = a.d;
  }

  void show(View from) {
    a.quiet();
    w = new Panel(a, T.s("Actions"), from, 452);
    fill();
    w.show();
  }

  private void fill() {
    w.body.removeAllViews();
    HorizontalScrollView h = new HorizontalScrollView(a);
    h.setHorizontalScrollBarEnabled(false);
    LinearLayout tabs = k.tabs(PAGES, null, page, n -> {
      page = n;
      fill();
    });
    h.addView(tabs);
    k.put(w.body, h);
    h.post(() -> {
      View v = ((ViewGroup) h.getChildAt(0)).getChildAt(Math.min(page, ((ViewGroup) h.getChildAt(0)).getChildCount() - 1));
      if (v != null) h.scrollTo(Math.max(0, v.getLeft() - k.dp(60)), 0);
    });
    k.gap(w.body, 8);
    in = k.put(w.body, k.col());
    if (page == 0) add();
    else if (page == 1) sheet();
    else if (page == 2) share();
    else if (page == 3) film();
    else if (page == 4) prefs();
    else help();
    w.fit();
  }

  private void add() {
    w.line(in, "image", T.s("Image from the tablet"), T.s("A photo, a saved panel, a reference."), () -> {
      w.close();
      a.ask("image/*", Atelier.PHOTO);
    });
    w.line(in, "text", T.s("Text"), T.s("Title, signature, sound effect."), () -> {
      w.close();
      new Letter(a).fresh(false);
    });
    w.line(in, "balloon", T.s("Comic balloon"), T.s("Speech, thought, shout, narration."), () -> {
      w.close();
      new Letter(a).fresh(true);
    });
    w.line(in, "panels", T.s("Page panels"), T.s("The frames of a page, on one layer."), this::panels);
    w.line(in, "copy", T.s("Copy and paste"), T.s("Also with three fingers down."), () -> {
      w.close();
      a.clipboard();
    });
  }

  private void panels() {
    w.close();
    Kit.Sheet s = k.sheet(T.s("Page panels~2"));
    s.say(T.s("They go on a new layer, on top. Draw on the layers below."));
    LinearLayout r = null;
    for (int i = 1; i < Pages.NAMES.length; i++) {
      int n = i;
      if (i % 2 == 1) {
        if (r != null) k.gap(s.body, 9);
        k.put(s.body, r = k.row());
      } else k.gap(r, 9);
      k.add(r, k.button(Pages.NAMES[i], Kit.SECOND, () -> {
        s.close();
        try {
          Bitmap b = Pages.frames(d.w, d.h, n);
          d.at = d.layers.size() - 1;
          a.insert(b, T.s("Panels"), 0, 0, false);
          b.recycle();
        } catch (OutOfMemoryError e) {
          k.toast(T.s("Not enough memory for another layer."));
        }
      }), 0, 48, 1);
    }
    s.show();
  }

  // ---- The sheet -------------------------------------------------------------------------------------

  private void sheet() {
    k.put(in, k.text(T.s("{0} × {1} pixels   ·   {2}{3} of {4}", d.w, d.h, d.layers.size(), d.layers.size() == 1 ? T.s(" layer") : T.s(" layers"), d.most()), 12.5f, Ink.DIM));
    k.gap(in, 6);
    w.line(in, "crop", T.s("Crop or extend the canvas"), T.s("Drag the edges over the drawing."), () -> {
      w.close();
      new Crop(a).start();
    });
    w.line(in, "fitin", T.s("Resize the drawing"), T.s("Everything grows or shrinks together."), this::resize);
    w.with(in, "film", T.s("Animation"), T.s("Each layer becomes a frame."), k.flip(T.s("Animation"), d.frames.on, yes -> {
      d.frames.on = yes;
      d.version++;
      a.slate.all();
      a.strip();
    }));
    boolean guide = a.slate.guide.kind != Guide.NONE;
    w.line(in, "guide", T.s("Drawing guides"), guide ? Guide.KINDS[a.slate.guide.kind] + (a.slate.guide.assist ? T.s(", guiding the stroke") : "") : T.s("Grid, isometric, perspective and symmetry."), () -> {
      w.close();
      new Rule(a).start();
    });
    w.with(in, "image", T.s("Reference window"), T.s("The whole drawing or a photo, always in view. Touch it and the color goes to the brush."), k.flip(T.s("Reference window"), a.mirror != null, yes -> {
      w.close();
      a.mirror(yes);
    }));
    w.line(in, "fliph", T.s("Flip the canvas horizontally"), null, () -> flip(true));
    w.line(in, "flipv", T.s("Flip the canvas vertically"), null, () -> flip(false));
    w.line(in, "edit", T.s("Drawing name"), d.title, () -> {
      w.close();
      k.ask(T.s("Drawing name"), T.s("Name"), d.title, T.s("Save"), s -> {
        if (s.trim().isEmpty()) return;
        d.title = s.trim().length() > 60 ? s.trim().substring(0, 60) : s.trim();
        d.version++;
        a.save(null);
      });
    });
  }

  /** Every layer turns over; doing it again undoes it, so nothing needs to be kept. */
  private void flip(boolean across) {
    d.flip(across);
    a.slate.all();
    a.did();
  }

  private void resize() {
    w.close();
    Kit.Sheet s = k.sheet(T.s("Drawing size"));
    s.say(T.s("Now: {0} × {1}. Undo brings back the previous size while the drawing is open.", d.w, d.h));
    int[] v = {100};
    TextView t = k.strong(d.w + " × " + d.h, 20, Ink.TEXT);
    k.gap(s.body, 4);
    k.put(s.body, t);
    TextView n = k.text("", 13, Ink.MUTED);
    k.gap(s.body, 3);
    k.put(s.body, n);
    int most = 100;
    while (most < 300 && Work.size(Math.round(d.w * (most + 5) / 100f), Math.round(d.h * (most + 5) / 100f)) && Work.most(a, Math.round(d.w * (most + 5) / 100f), Math.round(d.h * (most + 5) / 100f)) >= Math.max(2, d.used())) most += 5;
    int least = Math.max(10, (int) Math.ceil(4800f / Math.min(d.w, d.h)));
    Kit.Slid tell = (x, up) -> {
      v[0] = x;
      int nw = Math.round(d.w * x / 100f), nh = Math.round(d.h * x / 100f);
      t.setText(nw + " × " + nh);
      n.setText(T.s("{0}%   ·   up to {1} layers", x, Work.most(a, nw, nh)));
    };
    k.put(s.body, k.slider(T.s("Size"), Math.min(least, 100), most, 100, tell));
    tell.to(100, true);
    s.go(T.s("Change"), "check", Kit.MAIN, () -> {
      if (v[0] == 100) return;
      a.reshape(() -> Engine.scale(d.doc, Math.round(d.w * v[0] / 100f), Math.round(d.h * v[0] / 100f)), Math.round(d.w * v[0] / 100f), Math.round(d.h * v[0] / 100f));
    });
    s.show();
  }

  // ---- Sending it out ----------------------------------------------------------------------------------

  private void share() {
    k.put(in, k.text(T.s("The file stays in a folder on the tablet, and from there it can go by Bluetooth or email."), 12.5f, Ink.DIM));
    k.gap(in, 6);
    out("image", "PNG", T.s("The perfect image. With the background off, it comes out transparent."), Out.PNG);
    out("image", "JPEG", T.s("Lighter, to send."), Out.JPG);
    out("layers", T.s("PSD with layers"), T.s("Opens in Procreate on the iPad and in Photoshop."), Out.PSD);
    out("file", "PDF", T.s("For printing."), Out.PDF);
    out("file", T.s("Brisa project"), T.s("Everything as it is, to keep a copy."), Out.PROJECT);
    out("layers", T.s("PNG of each layer"), T.s("One folder with all of them."), Out.LAYERS);
    out("film", T.s("GIF of the layers"), T.s("Each layer is a frame."), Out.GIF);
    out("film", T.s("Video of the layers"), T.s("Each layer is a frame."), Out.MP4);
  }

  private void out(String icon, String name, String about, int kind) {
    w.line(in, icon, name, about, () -> {
      w.close();
      Out.make(a, kind);
    });
  }

  // ---- The film of how it was made -----------------------------------------------------------------------

  private void film() {
    java.io.File f = Reel.of(d.file);
    boolean any = f.length() > 200;
    k.put(in, k.text(any ? T.s("Brisa records the drawing with every stroke. Watch it, or take it as a video.") : T.s("Draw a little: Brisa keeps every stroke and makes the film by itself."), 12.5f, Ink.DIM));
    k.gap(in, 6);
    if (any) {
      w.line(in, "play", T.s("Watch"), T.s("The drawing coming to life, from the first stroke until now."), () -> {
        w.close();
        a.reel.play();
      });
      out("film", T.s("Half-minute video"), T.s("The right size to show around."), Out.BRIEF);
      out("film", T.s("Full video"), T.s("Every stroke that was kept."), Out.FILM);
      out("image", T.s("GIF of the drawing coming to life"), T.s("Small, plays anywhere."), Out.REELGIF);
    }
    w.with(in, "camera", T.s("Record while I draw"), null, k.flip(T.s("Record while I draw"), a.p.getBoolean("filmar", true), yes -> a.p.edit().putBoolean("filmar", yes).apply()));
    if (any) w.line(in, "trash", T.s("Delete the film"), T.s("{0} MB. The drawing stays.", Math.max(1, f.length() / Work.M)), () -> {
      w.close();
      k.confirm(T.s("Delete the film?"), T.s("The drawing does not change. A new film starts with the next stroke."), T.s("Delete"), Kit.DANGER, () -> {
        if (!f.delete()) k.toast(T.s("Could not delete."));
      });
    });
  }

  // ---- Settings -----------------------------------------------------------------------------------------------

  private void prefs() {
    Slate s = a.slate;
    w.line(in, "star", T.s("Quick menu"), T.s("Six buttons with what you use most. It also opens by holding the eyedropper on the side bar."), () -> {
      w.close();
      a.fast.show();
    });
    flip(T.s("Bars on the right side"), T.s("For those who draw with the left hand."), a.p.getBoolean("barraDireita", false), yes -> {
      a.p.edit().putBoolean("barraDireita", yes).apply();
      w.close();
      a.rebuild();
    });
    w.line(in, "zoomin", T.s("Gesture practice"), T.s("Pinch, rotate, undo and redo with your fingers. The app learns your pen."), () -> {
      w.close();
      a.practice();
    });
    flip(T.s("Ignore the palm of the hand"), T.s("The hand rests on the screen without leaving marks."), s.hand.guard, yes -> {
      s.hand.guard = yes;
      a.p.edit().putBoolean("guard", yes).apply();
    });
    flip(T.s("Only the pen draws"), T.s("For pens the tablet recognizes as a pen. The finger only moves the canvas."), s.penOnly, yes -> {
      s.penOnly = yes;
      a.p.edit().putBoolean("soCaneta", yes).apply();
    });
    flip(T.s("Hold to pick a color"), T.s("A still finger on the canvas opens the eyedropper."), s.holdPick, yes -> {
      s.holdPick = yes;
      a.p.edit().putBoolean("segurarCor", yes).apply();
    });
    flip(T.s("Hold to correct the shape"), T.s("At the end of the stroke, wait: the line becomes straight, the circle becomes round."), s.holdShape, yes -> {
      s.holdShape = yes;
      a.p.edit().putBoolean("segurarForma", yes).apply();
    });
    flip(T.s("Volume undoes and redoes"), T.s("The buttons on the side of the tablet."), a.p.getBoolean("volumeDesfaz", true), yes -> a.p.edit().putBoolean("volumeDesfaz", yes).apply());
    w.with(in, null, T.s("View mirrored"), T.s("Only the view flips, to find mistakes. The drawing does not change."), k.flip(T.s("View mirrored"), s.flip, yes -> s.mirror()));
  }

  private void flip(String name, String about, boolean on, Kit.Turned t) {
    w.with(in, null, name, about, k.flip(name, on, t));
  }

  private void help() {
    w.line(in, "info", T.s("How Brisa works"), T.s("The first-time tour, with pictures."), () -> {
      w.close();
      new Help(a).show(() -> {});
    });
    w.line(in, "zoomin", T.s("Gesture practice"), T.s("One at a time, on a canvas just for that."), () -> {
      w.close();
      a.practice();
    });
    k.gap(in, 6);
    String[][] all = {
      {T.s("2 fingers"), T.s("move, rotate and zoom the canvas")},
      {T.s("Quick pinch"), T.s("the whole canvas on the screen")},
      {T.s("Tap with 2 fingers"), T.s("undoes")},
      {T.s("Tap with 3 fingers"), T.s("redoes")},
      {T.s("3 fingers down"), T.s("copy and paste")},
      {T.s("3 fingers scrubbing"), T.s("clears the layer")},
      {T.s("Tap with 4 fingers"), T.s("only the canvas, no buttons")},
      {T.s("Hold a finger"), T.s("picks the color")},
      {T.s("Hold the eyedropper"), T.s("opens the quick menu, with six buttons you choose")},
      {T.s("Stop at the end of the stroke"), T.s("corrects the shape")},
      {T.s("Drag the color circle"), T.s("fills where you drop it")}
    };
    for (String[] s : all) {
      LinearLayout r = k.pad(k.row(), 10, 7);
      TextView t = k.strong(s[0], 13.5f, Ink.WARM);
      k.add(r, t, 150, -2);
      k.gap(r, 8);
      k.add(r, k.text(s[1], 13.5f, Ink.TEXT), 0, -2, 1);
      k.put(in, r);
    }
  }
}
