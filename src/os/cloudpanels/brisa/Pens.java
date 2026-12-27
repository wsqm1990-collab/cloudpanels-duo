package os.cloudpanels.brisa;

import android.content.Context;
import java.util.*;

/** The brushes of the studio, for whoever writes with them elsewhere. */
public final class Pens {
  private static List<Brush> all;

  private Pens() {}

  /** The drawings of the buttons. */
  public static void icons() {
    Icons.ready();
  }

  /** The numbers of a brush by its set and name; the size and the strength are still to be put. */
  public static synchronized float[] of(Context c, String id) {
    if (all == null) all = Brush.library(c);
    for (Brush b : all) if (b.id().equals(id)) return b.n.clone();
    return new Brush().n.clone();
  }
}
