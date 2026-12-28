package os.cloudpanels.notes;

import os.cloudpanels.brisa.Pens;
import os.cloudpanels.cloude.Ink;

/** The drawings of the buttons of this part. */
public final class Pictures {
  private static boolean done;

  private Pictures() {}

  public static synchronized void ready() {
    if (done) return;
    done = true;
    Pens.icons();
    Ink.icon("marker", "m9 14.5 8.6-9.2a1.6 1.6 0 0 1 2.3 0 1.6 1.6 0 0 1 0 2.3L11.5 17ZM9 14.5l2.5 2.5-1.6 1.7-3.9.6 1.3-3.2ZM4 21h9");
    Ink.icon("previous", "m14.5 6-6 6 6 6");
    Ink.icon("page", "M6.5 3.5h11v17h-11ZM9 8h6M9 11.5h6M9 15h3.5");
    Ink.icon("agenda", "M4.5 5.5h15v14.5h-15ZM4.5 10h15M8.5 3.5v4M15.5 3.5v4M8 13.5h2M14 13.5h2M8 16.7h2");
    Ink.icon("notebook", "M7 3.5h11.5v17H7ZM7 3.5a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2M10.5 8h4.5M3.5 8h3M3.5 12h3M3.5 16h3");
    Ink.icon("list", "m4 6.5 1.5 1.5L8 5.3M4 12.5 5.5 14 8 11.3M4 18.5 5.5 20 8 17.3M11.5 7h8.5M11.5 13h8.5M11.5 19h8.5");
    Ink.icon("palette", "M12 3.5a8.5 8.5 0 1 0 0 17c1.4 0 2-1 1.6-2.1-.5-1.3.4-2.4 1.8-2.4h1.9a3.2 3.2 0 0 0 3.2-3.2c0-5.2-3.8-9.3-8.5-9.3ZM7.6 12.2h.02M9.4 8.2h.02M14.2 7.6h.02");
    Ink.icon("find", "M10.5 4.5a6 6 0 1 0 0 12 6 6 0 0 0 0-12ZM15 15l5 5");
    Ink.icon("repeat", "M5 11V9.5a3 3 0 0 1 3-3h9.5M15 4l2.7 2.5L15 9M19 13v1.5a3 3 0 0 1-3 3H6.5M9 20l-2.7-2.5L9 15");
  }
}
