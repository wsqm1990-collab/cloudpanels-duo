package os.cloudpanels.play;

import android.content.res.AssetManager;
import android.graphics.Rect;
import android.graphics.RectF;
import java.io.*;
import java.util.*;

/**
 * A console as it was: its controller, from photos of a real one, and what its picture was seen on, with the place of everything that is
 * pressed. The middle of each controller is shorter than it was, for the buttons to have the size of the thumbs. Here is only where each
 * thing is, as assets/retro/cenas.txt says; what is seen is in Scenery.
 */
final class Scene {
  /** One thing that is pressed: where the finger finds it, and where its pictures are among the others, at rest and pressed. */
  static final class Part {
    final String id, kind;
    final float x, y, w, h;
    /** The middle of the picture, that is not always the one of the button: some are under the body, or have their name beside them. */
    final float px, py;
    final Rect up, down;
    /** One that goes around a corner: the middle of the circle, from where to where it is, and from which angle to which, and to which side. Null: it is not so. */
    float[] arc;

    Part(String[] l) {
      id = l[1];
      kind = l[2];
      x = f(l[3]);
      y = f(l[4]);
      w = f(l[5]);
      h = f(l[6]);
      up = rect(l, 7);
      px = f(l[11]);
      py = f(l[12]);
      down = l.length > 16 ? rect(l, 13) : null;
    }

    private static Rect rect(String[] l, int at) {
      int x = Integer.parseInt(l[at]), y = Integer.parseInt(l[at + 1]);
      return new Rect(x, y, x + Integer.parseInt(l[at + 2]), y + Integer.parseInt(l[at + 3]));
    }
  }

  private static float f(String s) {
    return Float.parseFloat(s);
  }

  final String name;
  final int wide, high;
  /** Where the picture of the game goes, and where its name is lit. Null: nowhere. */
  RectF picture = new RectF(), sign;
  /** What the picture was seen on: a television, the glass of an arcade, or the one of a console of the hand. */
  String glass = "";
  final List<Part> parts = new ArrayList<>();
  /** Where there is room for the buttons that he makes: the middle and how wide. */
  final List<float[]> rooms = new ArrayList<>();

  private Scene(String name, int wide, int high) {
    this.name = name;
    this.wide = wide;
    this.high = high;
  }

  Part part(String id) {
    for (Part p : parts) if (p.id.equals(id)) return p;
    return null;
  }

  // ---- Which one ---------------------------------------------------------------------------------------------------

  /** six: the controller of the Mega Drive with more buttons. tall: a game of an arcade whose screen stood up. */
  static String which(Machine m, boolean land, boolean six, boolean tall) {
    String side = land ? "-deitado" : "-pe";
    return m == Machine.MD ? (six ? "md6" : "md3") + side : m == Machine.MAME ? "mame" + side + (tall ? "-alto" : "") : m.id + side;
  }

  private static Map<String, Scene> all;

  static synchronized Scene of(AssetManager a, String name) {
    if (all == null)
      try (BufferedReader in = new BufferedReader(new InputStreamReader(a.open("retro/cenas.txt"), "UTF-8"))) {
        Map<String, Scene> l = new HashMap<>();
        Scene s = null;
        for (String t; (t = in.readLine()) != null; ) {
          String[] x = t.split(" ");
          switch (x[0]) {
            case "cena": l.put(x[1], s = new Scene(x[1], Integer.parseInt(x[2]), Integer.parseInt(x[3]))); break;
            case "imagem": s.picture = new RectF(f(x[1]), f(x[2]), f(x[3]), f(x[4])); break;
            case "letreiro": s.sign = new RectF(f(x[1]), f(x[2]), f(x[3]), f(x[4])); break;
            case "filtro": s.glass = x[1]; break;
            case "tecla": s.parts.add(new Part(x)); break;
            case "arco": {
              float[] v = new float[x.length - 2];
              for (int i = 0; i < v.length; i++) v[i] = f(x[i + 2]);
              s.part(x[1]).arc = v;
              break;
            }
            case "vaga": s.rooms.add(new float[] {f(x[1]), f(x[2]), f(x[3])}); break;
            default: // What is said to people.
          }
        }
        all = l;
      } catch (IOException | RuntimeException e) {
        android.util.Log.w("duo", "cenas", e);
        return null;
      }
    return all.get(name);
  }
}
