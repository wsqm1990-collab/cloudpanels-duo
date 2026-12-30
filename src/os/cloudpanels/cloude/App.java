package os.cloudpanels.cloude;

import android.app.Application;
import android.content.Context;

/** The first thing of the app to open: the language, before anything is said in it. */
public class App extends Application {
  protected void attachBaseContext(Context c) {
    super.attachBaseContext(c);
    // This thread is the one that draws and that hears the finger: it comes before whatever works where nobody sees.
    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DISPLAY);
    T.start(c);
    os.cloudpanels.play.Hint.from(c.getAssets());
  }
}
