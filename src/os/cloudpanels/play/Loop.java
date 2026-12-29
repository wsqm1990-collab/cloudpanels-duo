package os.cloudpanels.play;

import android.os.Process;
import android.view.Surface;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** The thread of the game. Everything that touches the engine is done here, between one picture and the next. */
final class Loop extends Thread {
  private final ArrayDeque<Runnable> todo = new ArrayDeque<>();
  private boolean quit, rests = true, window;
  /** How many pictures of the game for each one on the screen. */
  volatile int speed = 1;
  /** Time goes the other way. */
  volatile boolean back;
  /** Called from here after each picture that is new. */
  volatile Runnable drew;
  /** Who feels it when the game shakes the controller. */
  volatile Feel feel;
  private int shook;

  Loop() {
    super("jogo");
  }

  void post(Runnable r) {
    synchronized (todo) {
      todo.add(r);
      todo.notifyAll();
    }
  }

  /** The same, and waits until it is done. False: it took too long. */
  boolean now(Runnable r, long ms) {
    if (Thread.currentThread() == this) {
      r.run();
      return true;
    }
    if (!isAlive()) return false;
    CountDownLatch done = new CountDownLatch(1);
    post(
        () -> {
          try {
            r.run();
          } finally {
            done.countDown();
          }
        });
    try {
      return done.await(ms, TimeUnit.MILLISECONDS);
    } catch (InterruptedException e) {
      return false;
    }
  }

  /** The game stops, and the last picture stays. */
  void rest(boolean yes) {
    post(
        () -> {
          if (rests == yes) return;
          rests = yes;
          if (yes) shake(0);
          Engine.rest(yes);
        });
  }

  void surface(Surface s) {
    Runnable r =
        () -> {
          window = Engine.window(s) && s != null;
          if (window) Engine.draw();
        };
    // Android takes the window away as soon as this returns.
    if (s == null) now(r, 2000);
    else post(r);
  }

  void redraw() {
    post(
        () -> {
          if (window && rests) Engine.draw();
        });
  }

  void quit() {
    synchronized (todo) {
      quit = true;
      todo.notifyAll();
    }
  }

  private void shake(int s) {
    if (s == shook) return;
    shook = s;
    Feel f = feel;
    if (f != null) f.game(s);
  }

  public void run() {
    Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY);
    while (true) {
      Runnable r;
      synchronized (todo) {
        while ((r = todo.poll()) == null && (rests || !window) && !quit)
          try {
            todo.wait();
          } catch (InterruptedException e) {
            quit = true;
          }
        if (r == null && quit) break;
      }
      if (r != null) {
        r.run();
        continue;
      }
      boolean fresh = Engine.step(speed, back);
      shake(back ? 0 : Engine.shake());
      Runnable d = drew;
      if (fresh && d != null) d.run();
    }
    shake(0);
    Engine.window(null);
    Engine.close();
  }
}
