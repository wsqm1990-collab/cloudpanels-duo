package os.cloudpanels.cloude;

import android.app.Application;
import android.content.Context;

/** The first thing of the app to open: the language, before anything is said in it. */
public class App extends Application {
  protected void attachBaseContext(Context c) {
    super.attachBaseContext(c);
    T.start(c);
  }
}
