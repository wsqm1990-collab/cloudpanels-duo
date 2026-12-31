package os.cloudpanels.books;

import android.content.SharedPreferences;
import os.cloudpanels.cloude.T;

/** How the pages look, as he chose. The same for every book. */
final class Look {
  /** The files of each face; what it is called; and by how much it goes to look as large as the others. */
  static final String[] FACES = {"literata", "garamond", "bitter", "atkinson", "dislexia"}, NAMES = {"Literata", "Garamond", T.s("Sturdy"), "Atkinson", T.s("Dyslexia")};
  static final float[] TO = {1, 1.12f, .95f, .97f, .86f};
  static final int[] SIZES = {15, 17, 19, 21, 24, 27, 30, 34, 38, 43, 50, 58}, MARGINS = {26, 44, 66};
  static final float[] SPACES = {1.25f, 1.42f, 1.66f};

  /** The paper; the letters; what is said in a low voice; and what leads to somewhere. */
  static final int[][] PAPERS = {
    {0xfff9f5ea, 0xff241f19, 0xff9a9080, 0xff22568f}, {0xffffffff, 0xff141414, 0xff8e8e8e, 0xff1c5a9c}, {0xfff2e5cc, 0xff40301f, 0xffa48d6c, 0xff7a4a14},
    {0xffdde9d6, 0xff20301f, 0xff869a7d, 0xff1f6148}, {0xff34373c, 0xffd6d8da, 0xff8b9097, 0xff9cc4ef}, {0xff000000, 0xffaeb3b8, 0xff666c73, 0xff86acd6}
  };
  /** What he paints the words with: on the light papers, and on the dark ones. */
  static final int[][] GLOWS = {{0xffffdf6b, 0xffa9e08f, 0xffa9d5f5, 0xfff7b7cd}, {0xff66571a, 0xff33622d, 0xff215273, 0xff73304b}};
  static final String[] GLOW = {T.s("Yellow"), T.s("Green"), T.s("Blue"), T.s("Pink")};
  static final String[] PAPER = {T.s("Paper"), T.s("White"), T.s("Sepia"), T.s("Green"), T.s("Gray"), T.s("Night")};

  int face, size, space, margin, paper;
  boolean even, cuts, two;

  static Look of(SharedPreferences p) {
    Look l = new Look();
    l.face = in(p.getInt("letra", 0), FACES.length);
    l.size = in(p.getInt("tamanho", 4), SIZES.length);
    l.space = in(p.getInt("linhas", 1), SPACES.length);
    l.margin = in(p.getInt("margem", 1), MARGINS.length);
    l.paper = in(p.getInt("fundo", 0), PAPERS.length);
    l.even = p.getBoolean("reto", true);
    l.cuts = p.getBoolean("silabas", true);
    l.two = p.getBoolean("colunas", true);
    return l;
  }

  private static int in(int n, int many) {
    return Math.max(0, Math.min(many - 1, n));
  }

  /** One that stays as it is, for who works apart. */
  Look twin() {
    Look l = new Look();
    l.face = face;
    l.size = size;
    l.space = space;
    l.margin = margin;
    l.paper = paper;
    l.even = even;
    l.cuts = cuts;
    l.two = two;
    return l;
  }

  void keep(SharedPreferences p) {
    p.edit().putInt("letra", face).putInt("tamanho", size).putInt("linhas", space).putInt("margem", margin).putInt("fundo", paper).putBoolean("reto", even).putBoolean("silabas", cuts).putBoolean("colunas", two).apply();
  }

  boolean dark() {
    return paper >= 4;
  }

  /** In points of the screen. */
  float size(float density) {
    return SIZES[size] * TO[face] * density;
  }

  /** What changes where the pages begin and end: with another one, they have to be made again. The number is of the way they are made. */
  String mark(int width, int height) {
    return "1/" + face + "/" + size + "/" + space + "/" + margin + "/" + (even ? 1 : 0) + (cuts ? 1 : 0) + (two ? 1 : 0) + "/" + width + "x" + height;
  }
}
