package os.cloudpanels.play;

/** Cuts a drawing out of its paper, and puts a white edge around it. Only numbers in, and only numbers out. */
final class Scissors {
  private Scissors() {}

  private static int far(int a, int b) {
    return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255));
  }

  /**
   * What is around the drawing goes away: nothing, or a paper of one colour, up to where the drawing begins. White that is closed inside of
   * its lines stays. A picture that fills everything, as a photo, is cut in a circle. Back: from where to where there is something. Null:
   * nowhere.
   */
  static int[] pieces(int[] px, int w, int h) {
    int n = w * h, open = 0, edge = 0;
    for (int i = 0; i < n; i++) {
      int x = i % w, y = i / w;
      if (x > 0 && y > 0 && x < w - 1 && y < h - 1) continue;
      edge++;
      if (px[i] >>> 24 < 40) open++;
    }
    int gone = 0;
    if (open * 10 >= edge * 3) gone = n; // It was cut already.
    else {
      int[] corner = {px[0], px[w - 1], px[n - w], px[n - 1]};
      int paper = corner[0], worst = 0;
      for (int c : corner) worst = Math.max(worst, far(c, paper));
      if (worst <= 60) {
        int[] line = new int[n];
        boolean[] out = new boolean[n];
        int from = 0, to = 0;
        for (int i = 0; i < n; i++) {
          int x = i % w, y = i / w;
          if ((x == 0 || y == 0 || x == w - 1 || y == h - 1) && far(px[i], paper) <= 90) {
            out[i] = true;
            line[to++] = i;
          }
        }
        while (from < to) {
          int i = line[from++], x = i % w;
          int[] near = {x > 0 ? i - 1 : -1, x < w - 1 ? i + 1 : -1, i - w, i + w};
          for (int j : near) {
            if (j < 0 || j >= n || out[j] || far(px[j], paper) > 90) continue;
            out[j] = true;
            line[to++] = j;
          }
        }
        gone = to;
        if (gone * 100 >= n * 3) for (int i = 0; i < n; i++) if (out[i]) px[i] = 0;
      }
      if (gone * 100 < n * 3) {
        float r = Math.min(w, h) / 2f;
        for (int i = 0; i < n; i++) {
          float d = (float) Math.hypot(i % w + .5f - w / 2f, i / w + .5f - h / 2f), a = Math.max(0, Math.min(1, r - d));
          px[i] = px[i] & 0xffffff | Math.round((px[i] >>> 24) * a) << 24;
        }
      }
    }
    int l = w, t = h, r = 0, b = 0, there = 0;
    for (int i = 0; i < n; i++) {
      if (px[i] >>> 24 < 40) continue;
      there++;
      int x = i % w, y = i / w;
      l = Math.min(l, x);
      t = Math.min(t, y);
      r = Math.max(r, x + 1);
      b = Math.max(b, y + 1);
    }
    return there < 30 || r - l < 4 && b - t < 4 ? null : new int[] {l, t, r, b};
  }

  /** The same with a white edge around it, so wide. */
  static int[] edged(int[] px, int side, int wide) {
    int[] o = new int[px.length];
    for (int y = 0; y < side; y++)
      for (int x = 0; x < side; x++) {
        float white = 0;
        for (int dy = -wide; dy <= wide; dy++) {
          int v = y + dy;
          if (v < 0 || v >= side) continue;
          for (int dx = -wide; dx <= wide; dx++) {
            int u = x + dx;
            if (u < 0 || u >= side) continue;
            float reach = wide + .5f - (float) Math.sqrt(dx * dx + dy * dy);
            if (reach > 0) white = Math.max(white, (px[v * side + u] >>> 24) * Math.min(1, reach));
          }
        }
        int c = px[y * side + x];
        float a = (c >>> 24) / 255f, e = white / 255f * (1 - a), all = a + e;
        if (all <= 0) continue;
        int r = Math.round(((c >> 16 & 255) * a + 255 * e) / all), g = Math.round(((c >> 8 & 255) * a + 255 * e) / all), b = Math.round(((c & 255) * a + 255 * e) / all);
        o[y * side + x] = Math.min(255, Math.round(all * 255)) << 24 | r << 16 | g << 8 | b;
      }
    return o;
  }
}
