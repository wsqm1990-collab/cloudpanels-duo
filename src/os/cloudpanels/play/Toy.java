package os.cloudpanels.play;

import android.graphics.Bitmap;

/** A little game that nobody can play, drawn dot by dot for the lessons: somebody with a cape runs over the roofs at night. */
final class Toy {
  static final int W = 160, H = 112;
  private static final int[] SKY = {0xff141a3c, 0xff1b2350, 0xff252e66, 0xff34397a, 0xff4a4488, 0xff66508f, 0xff865c92};
  private static final String[][] HERO = {
    {
      "......hhhh......",
      ".....hhhhhh.....",
      ".....hssess.....",
      ".....hsssss.....",
      "......ssss......",
      "..ccccbbbbb.....",
      ".cccccbbybbs....",
      ".ccccbbbbbbs....",
      "cccc.bbbbbb.....",
      "cccc..bbbb......",
      ".cc...rrrr......",
      "......bb.bb.....",
      ".....bb...bb....",
      "....bb.....bb...",
      "....kk.....kkk..",
      "................"
    },
    {
      "......hhhh......",
      ".....hhhhhh.....",
      ".....hssess.....",
      ".....hsssss.....",
      "......ssss......",
      "...cccbbbbb.....",
      "..ccccbbybb.....",
      ".cccccbbbbbs....",
      ".cccc.bbbbbs....",
      "cccc..bbbb......",
      "ccc...rrrr......",
      ".c.....bbb......",
      ".......bbb......",
      "......bb.b......",
      "......kk.kk.....",
      "................"
    },
    {
      "......hhhh..s...",
      ".....hhhhhh.s...",
      ".....hssess.b...",
      "cc...hsssssbb...",
      "cccc..ssssbb....",
      ".cccccbbbbb.....",
      "..ccccbbybb.....",
      "...cccbbbbb.....",
      "....c.bbbbb.....",
      "......bbbbb.....",
      "......rrrrrbb...",
      ".....bbb..bbbk..",
      "....bbb.....kk..",
      "...bbb..........",
      "...kk...........",
      "................"
    }
  };

  final Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
  private final int[] px = new int[W * H];

  private void box(int x, int y, int w, int h, int c) {
    for (int j = Math.max(0, y); j < Math.min(H, y + h); j++) for (int i = Math.max(0, x); i < Math.min(W, x + w); i++) px[j * W + i] = c;
  }

  private static int hash(int n) {
    n = (n ^ 61) ^ (n >>> 16);
    n *= 9;
    n ^= n >>> 4;
    n *= 0x27d4eb2d;
    return (n ^ n >>> 15) & 0x7fffffff;
  }

  /** Where the roof is under the point x of the street. Below the picture: there is none. */
  static int roof(int x) {
    int n = Math.floorMod(x, 208);
    return n < 92 ? 84 : n < 122 ? H + 30 : 78;
  }

  /** at: how far he has run; up: how high over the roof; back: time goes the other way. */
  Bitmap draw(float at, float y, int pose, boolean back, int beat) {
    int run = Math.round(at);
    for (int j = 0; j < H; j++) box(0, j, W, 1, SKY[Math.min(SKY.length - 1, j * SKY.length / 92)]);
    for (int i = 0; i < 34; i++) {
      int h = hash(i * 7 + 3), sx = Math.floorMod(h % 400 - run / 14, W), sy = h / 400 % 54;
      box(sx, sy, 1, 1, (h / 9 + beat / 9) % 7 == 0 ? 0xffffffff : 0xff8f9bd6);
    }
    // The moon.
    for (int j = -13; j <= 13; j++) for (int i = -13; i <= 13; i++) if (i * i + j * j <= 170) {
      int mx = 122 + i, my = 26 + j;
      box(mx, my, 1, 1, (i + 4) * (i + 4) + (j - 3) * (j - 3) < 12 || (i - 5) * (i - 5) + (j + 5) * (j + 5) < 7 ? 0xffe6d3a0 : 0xfffff0c4);
    }
    town(run / 5, 22, 30, 0xff2b2a5e, 0);
    town(run / 2, 30, 14, 0xff1d1b45, 0xffffc95a);
    // The roof he runs on, with its edge of bricks.
    for (int x = 0; x < W; x++) {
      int r = roof(run + x);
      if (r >= H) continue;
      box(x, r, 1, H - r, Math.floorMod(run + x, 8) == 0 ? 0xff3a1f33 : 0xff5a2d45);
      box(x, r, 1, 3, Math.floorMod(run + x, 8) == 0 ? 0xff9c4a52 : 0xffd2685a);
      box(x, r + 3, 1, 1, 0xff2a1428);
      for (int j = r + 9; j < H; j += 7) box(x, j, 1, 1, 0xff3a1f33);
    }
    for (int i = 0; i < 8; i++) {
      int cx = 24 + i * 26 - Math.floorMod(run, 26), world = run + cx;
      if (roof(world) >= H || Math.floorMod(world / 26, 3) == 0 || cx < 58) continue;
      coin(cx, roof(world) - 17 - (beat / 8 + i) % 4 / 2, (beat / 5 + i) % 4);
    }
    hero(44, Math.round(y) - 15, pose);
    if (back)
      for (int j = 0; j < H; j++) {
        // As in a tape going back.
        int s = j % 23 == (beat * 3) % 23 || j % 23 == (beat * 3 + 1) % 23 ? 5 : 0;
        for (int x = 0; x < W; x++) {
          int c = px[j * W + Math.min(W - 1, x + s)], g = ((c >> 16 & 255) * 3 + (c >> 8 & 255) * 5 + (c & 255) * 2) / 10;
          px[j * W + x] = s > 0 ? 0xff000000 | (g + 90 > 255 ? 255 : g + 90) * 0x10101 : 0xff000000 | (g * 9 / 10) << 16 | g << 8 | Math.min(255, g * 12 / 10);
        }
      }
    b.setPixels(px, 0, W, 0, 0, W, H);
    return b;
  }

  private void town(int run, int high, int wide, int c, int lamp) {
    int step = wide + 6;
    for (int i = -1; i < W / step + 2; i++) {
      int n = i + Math.floorDiv(run, step), h = hash(n * 13 + wide), x = i * step - Math.floorMod(run, step), t = 84 - high - h % high;
      box(x, t, wide + h % 7, H, c);
      if (h % 3 == 0) box(x + wide / 2, t - 6, 1, 6, c);
      if (lamp != 0) for (int k = 0; k < 5; k++) if ((h >> k & 1) == 0) box(x + 2 + k % 2 * 5, t + 4 + k * 6, 2, 3, lamp);
    }
  }

  private void coin(int x, int y, int turn) {
    int w = turn == 0 ? 6 : turn == 2 ? 2 : 4;
    box(x + 3 - w / 2, y, w, 8, 0xffffd34a);
    box(x + 3 - w / 2, y, 1, 8, 0xffb87a1e);
    if (w > 3) box(x + 2, y + 2, 1, 4, 0xfffff4b8);
  }

  private void hero(int x, int y, int pose) {
    String[] s = HERO[pose];
    for (int j = 0; j < s.length; j++)
      for (int i = 0; i < 16; i++) {
        int c = ink(s[j].charAt(i));
        if (c != 0) box(x + i, y + j, 1, 1, c);
      }
  }

  private static int ink(char c) {
    switch (c) {
      case 'h': return 0xff2a1a1c;
      case 's': return 0xffe9b48c;
      case 'e': return 0xff1a1420;
      case 'b': return 0xff2a3350;
      case 'c': return 0xffc5ef62;
      case 'y': return 0xffc5ef62;
      case 'r': return 0xffff8a3c;
      case 'k': return 0xffff8a3c;
      default: return 0;
    }
  }

  /** Only him, sixteen dots by sixteen. */
  static Bitmap hero(int pose) {
    Bitmap b = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
    for (int j = 0; j < 16; j++) for (int i = 0; i < 16; i++) b.setPixel(i, j, ink(HERO[pose][j].charAt(i)));
    return b;
  }
}
