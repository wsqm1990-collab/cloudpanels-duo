package os.cloudpanels.play;

import android.content.Context;
import android.os.SystemClock;
import java.io.*;

/** Só no ensaio: um motor de vibrar que não treme, e anota o que lhe pediram, e quando. O emulador não tem nenhum. */
public final class Motor implements Feel.Motor {
  private final File f;

  private Motor(File f) {
    this.f = f;
  }

  public static void put(Context c) {
    Feel.made = new Motor(new File(c.getFilesDir(), "toques.txt"));
  }

  public boolean there() {
    return !new File("/data/local/tmp/sem-motor").exists();
  }

  public void go(long[] pattern, boolean again) {
    StringBuilder s = new StringBuilder(again ? "sempre" : "vez");
    for (long x : pattern) s.append(' ').append(x);
    note(s);
  }

  public void stop() {
    note("para");
  }

  private synchronized void note(CharSequence s) {
    try (FileWriter w = new FileWriter(f, true)) {
      w.write(SystemClock.uptimeMillis() + " " + s + "\n");
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
