package os.cloudpanels.brisa;

import os.cloudpanels.cloude.Ink;

/** The drawings of the studio's buttons. */
final class Icons {
  private Icons() {}

  private static boolean done;

  static synchronized void ready() {
    if (done) return;
    done = true;
    Ink.icon("pause", "M8 5.5h2.8v13H8ZM13.2 5.5H16v13h-2.8Z");
    Ink.icon("balloon", "M12 4.4c4.9 0 8.6 2.7 8.6 6.3S16.9 17 12 17c-.8 0-1.5-.1-2.2-.2L6 20l.5-4.3c-1.9-1.1-3.1-2.9-3.1-5C3.4 7.1 7.1 4.4 12 4.4Z");
    Ink.icon("guide", "M4 4.5h16v15H4ZM9.3 4.5v15M14.7 4.5v15M4 9.5h16M4 14.5h16");
    Ink.icon("crop", "M7 3v14h14M3 7h14v14");
    Ink.icon("pen", "m4 20 1.3-5L16 4.3a1.9 1.9 0 0 1 2.7 0l1 1a1.9 1.9 0 0 1 0 2.7L9 18.7ZM14 6.3l3.7 3.7");
    Ink.icon("corner", "M20 10 10 20M20 15.5 15.5 20");
    Ink.icon("brush", "M20.5 3.5c-5 1.8-9.2 5.6-11.3 8.9l2.4 2.4c3.3-2.1 7.1-6.3 8.9-11.3ZM8.4 13.6c-2 0-3.2 1.4-3.2 3.1 0 1.4-.9 2.6-2.2 3 3.2 1 7.6.2 7.6-3.5 0-1.4-1-2.6-2.2-2.6Z");
    Ink.icon("smudge", "M9 12.5V5.4a1.5 1.5 0 0 1 3 0v5.1m0-.6a1.5 1.5 0 0 1 3 0v1.2m0-.2a1.5 1.5 0 0 1 3 0v4.4c0 3.1-2.1 5.6-5.4 5.6-2.9 0-4.4-1.4-5.5-3.5l-2.3-3.9a1.4 1.4 0 0 1 2.3-1.5L9 14.6");
    Ink.icon("eraser", "m14 4.6 5.6 5.6-8.3 8.3H7.5l-3.1-3.1a1.6 1.6 0 0 1 0-2.2ZM9.2 9.4l5.6 5.6M6 20.5h13");
    Ink.icon("layers", "m12 3.6-8.6 4.8 8.6 4.8 8.6-4.8ZM4.4 12.4 12 16.7l7.6-4.3M4.4 16.1 12 20.4l7.6-4.3");
    Ink.icon("wand", "M4.5 19.5 14.8 9.2m-1.9-1.9 3.8 3.8M18.5 3.5v3.4M16.8 5.2h3.4M8 4v2.4M6.8 5.2h2.4M19.6 14v2.4M18.4 15.2h2.4");
    Ink.icon("lasso", "M12 4.6c4.8 0 8.4 2 8.4 4.9s-3.6 4.9-8.4 4.9-8.4-2-8.4-4.9S7.2 4.6 12 4.6ZM7 13.9c-1.7.7-1.8 2.7-.1 3.1 1.6.4 1.6 2.3-.6 3.4");
    Ink.icon("arrowhead", "m5 4 14.4 6-6.1 2.3L11 18.4Z");
    Ink.icon("undo", "M9 6.5 4.5 11 9 15.5M5 11h9.3a4.7 4.7 0 0 1 0 9.4H11.5");
    Ink.icon("redo", "m15 6.5 4.5 4.5-4.5 4.5M19 11H9.7a4.7 4.7 0 0 0 0 9.4h2.8");
    Ink.icon("picker", "m13 7 4 4M15.6 4.4a2.5 2.5 0 0 1 3.6 0 2.5 2.5 0 0 1 0 3.6l-2.7 2.7-3.6-3.6ZM13.6 8.4 5.5 16.5 4.4 19.6l3.1-1.1 8.1-8.1");
    Ink.icon("fliph", "M12 3.5v17M9 7 4 17h5ZM15 7l5 10h-5Z");
    Ink.icon("flipv", "M3.5 12h17M7 9 17 4v5ZM7 15l10 5v-5Z");
    Ink.icon("turn45", "M19.5 12a7.5 7.5 0 1 1-2.4-5.5M19.6 3.6v3.9h-3.9");
    Ink.icon("fitin", "M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5M9 9h6v6H9Z");
    Ink.icon("reset", "M4.5 12a7.5 7.5 0 1 0 2.4-5.5M4.4 3.6v3.9h3.9");
    Ink.icon("rect", "M4.5 6h15v12h-15Z");
    Ink.icon("oval", "M12 6c4.6 0 8 2.6 8 6s-3.4 6-8 6-8-2.6-8-6 3.4-6 8-6Z");
    Ink.icon("auto", "M12 3.6v3M12 17.4v3M3.6 12h3M17.4 12h3M6 6l2 2M16 16l2 2M18 6l-2 2M8 16l-2 2M12 9.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4Z");
    Ink.icon("copy", "M8.5 8.5h11v11h-11ZM15.5 8.5v-4h-11v11h4");
    Ink.icon("invert", "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16ZM12 4v16M12 8h3.6M12 12h7.6M12 16h5.6");
    Ink.icon("feather", "M4 12h2M8 12h1M11.5 12h.6M14 6.4h5.6M14 12h5.6M14 17.6h5.6");
    Ink.icon("bucket", "m11 4 8 8-7.2 7.2a1.6 1.6 0 0 1-2.2 0l-5.8-5.8a1.6 1.6 0 0 1 0-2.2ZM8.6 6.4 6 3.8M4 12.5h14.4M20.4 15.5c1 1.4 1.4 2.2 1.4 3a1.5 1.5 0 0 1-3 0c0-.8.5-1.6 1.6-3Z");
    Ink.icon("mask", "M4.5 5h15v14h-15ZM12 8.4a3.6 3.6 0 1 0 0 7.2 3.6 3.6 0 0 0 0-7.2Z");
    Ink.icon("clip", "M7 4.5v9.2a4 4 0 0 0 4 4h8M15.6 14.2l3.6 3.5-3.6 3.5");
    Ink.icon("merge", "M12 4v9.5M8 10l4 4 4-4M4.5 18.5h15");
    Ink.icon("curve", "M4 20C9 20 8 12 12 12s3-8 8-8M4 4v16h16");
    Ink.icon("blur", "M12 3.5S5.5 10.4 5.5 14.4a6.5 6.5 0 0 0 13 0C18.5 10.4 12 3.5 12 3.5ZM9 15a3 3 0 0 0 3 3");
    Ink.icon("film", "M4 5.5h16v13H4ZM8 5.5v13M16 5.5v13M4 9.8h4M4 14.2h4M16 9.8h4M16 14.2h4");
    Ink.icon("share", "M12 15V3.8M8 7.6l4-4 4 4M6 11.5H4.8v8.7h14.4v-8.7H18");
    Ink.icon("text", "M5 6.5V5h14v1.5M12 5v14M9.5 19h5");
    Ink.icon("canvas", "M5 4.5h14v15H5ZM5 9h14M9.5 9v10.5");
    Ink.icon("liquid", "M4 8c2.7-3 5.3-3 8 0s5.3 3 8 0M4 13c2.7-3 5.3-3 8 0s5.3 3 8 0M4 18c2.7-3 5.3-3 8 0s5.3 3 8 0");
    Ink.icon("stamp", "M9.5 4.5h5l-.8 6h4.8v4H5.5v-4h4.8ZM5.5 19h13");
    Ink.icon("group", "M3.8 7V5.5h5.6L11 7.4h9.2v11H3.8Z");
    Ink.icon("drag", "M5 9h14M5 14.5h14");
    Ink.icon("star", "m12 4 2.4 5.2 5.6.6-4.2 3.8 1.2 5.6-5-2.9-5 2.9 1.2-5.6L4 9.8l5.6-.6Z");
  }
}
