package os.cloudpanels.reader;

import android.media.*;
import android.os.Process;
import java.util.regex.Pattern;
import os.cloudpanels.brisa.Engine;

/**
 * What goes behind the voice: the music of the page, the place where it happens, and what the big letters
 * say. The engine makes all of it while it plays; nothing is downloaded and nothing is kept.
 */
final class Band {
  private static final int RATE = 22050;
  private final short[] some = new short[1024];
  private long sound = Engine.soundNew();
  private Thread thread;
  private boolean awake, gone;

  synchronized void set(boolean music, boolean effects) {
    if (sound != 0) Engine.soundSet(sound, music, effects);
  }

  synchronized void scene(String mood, int intensity, String place) {
    if (sound == 0) return;
    Engine.soundScene(sound, mood, intensity, place);
    wake();
  }

  /** Gives how many seconds it takes. */
  synchronized float play(String what, int intensity) {
    if (sound == 0) return 0;
    float t = Engine.soundPlay(sound, what, intensity);
    if (t > 0) wake();
    return t;
  }

  /** Somebody is talking. */
  synchronized void duck(boolean on) {
    if (sound != 0) Engine.soundDuck(sound, on);
  }

  synchronized void hush() {
    if (sound != 0) Engine.soundStop(sound, .8f);
  }

  synchronized void close() {
    gone = true;
    notifyAll();
    if (thread == null) free();
  }

  private void free() {
    if (sound != 0) Engine.soundFree(sound);
    sound = 0;
  }

  private void wake() {
    awake = true;
    if (thread == null && !gone) {
      thread = new Thread(this::run, "sons");
      thread.start();
    }
    notifyAll();
  }

  private void run() {
    Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
    AudioTrack out = null;
    try {
      int room = Math.max(AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), 6144);
      out = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, room, AudioTrack.MODE_STREAM);
      boolean on = false;
      while (true) {
        int n;
        synchronized (this) {
          while (!gone && !awake) {
            if (on) out.stop(); // What was already given to it is still heard.
            on = false;
            wait();
          }
          if (gone) break;
          n = Engine.soundFill(sound, some, some.length);
          awake = Engine.soundBusy(sound);
        }
        if (!on) out.play();
        on = true;
        if (out.write(some, 0, n) < 0) break;
      }
    } catch (InterruptedException | RuntimeException e) {
      // Without sound, then. The voice goes on.
    } finally {
      if (out != null) out.release();
      synchronized (this) {
        gone = true;
        free();
      }
    }
  }

  // ---- What the letters say --------------------------------------------------------------------------

  private static final String[][] WORDS = {
    {"web", "thwi?pp?|thwp|thwap"}, {"gunfire", "rat-?a-?tat|ratatat|brr+a+p|budda|dakka|takka|brakka|blat-?blat"}, {"explosion", "k?a-?boo+m|ba-?doo+m|kra-?boo+m|boo+m|fwoo+m|ka-?blam|kablooey|blooo?m"},
    {"thunder", "thunder|krakoo+m|kra+ck?-?a-?boo+m"}, {"gunshot", "\\bbang|\\bblam|\\bblat|\\bkrack?-?ow|\\bbla+m|\\bpakow|\\bchak"}, {"laser", "\\bpew|zarr?k|zwa+p|vwee|zee+ow"},
    {"zap", "zz+a?p|z+a+p|bzz+t?|kzz+t?|zzt|crackle|vzz+t?"}, {"slash", "shi+n+g|schwi+n+g|shink|snikt|slash|slice|shunk|chi+ng"}, {"glass", "tinkle|shatter|kr?i?ssh|krsh|crsh"},
    {"crash", "crash|krash|kerash|smash|kersmash|wreck"}, {"punch", "\\bk?a?pow|wha+m|thwa+ck|wha+ck|sma+ck|\\bba+m|biff|\\bsock|thok|kra+k|\\bwhap|kapow|\\bpunch|\\boof|\\bwump"},
    {"whoosh", "wh?oo+sh|fwoo+sh|swoo+sh|zoo+m|whsh|fwip|swish|vwoo+sh|whizz?"}, {"thud", "thu+d|thu+mp|flump|clunk|klunk|plop|whump|\\bdoof"}, {"footsteps", "tap tap|stomp|clomp|tromp|step|kla+k|clack"},
    {"knock", "knock|\\btoc\\b|\\btok\\b|rap rap"}, {"door", "slam|cree+a+k|ka-?chunk|\\bchunk|\\bclick"}, {"metal", "cla+ng|kla+ng|kling|cla+nk|kla+nk|\\btang|\\btin+g|\\bdink"},
    {"splash", "splash|sploo+sh|splish|splosh|splat|glug|blub|bloop"}, {"roar", "roa+r|rawr|ra+a+rgh|gra+a+h|gr+o+a+r|snarl|\\bgrr+"}, {"alarm", "wee-?oo|weeoo|whoop|alarm|blare|\\bwail"},
    {"beep", "bee+p|\\bbip|\\bblip|\\bboop|blee+p|\\bping"}, {"ring", "\\bri+n+g|brr+i+n+g|\\btri+m|\\bdi+n+g|\\bdo+n+g|\\bbo+n+g"}, {"engine", "vroo+m|vrr+|brr+m|\\bputt|\\bchug"},
    {"screech", "scree+ch|skree+|skrr+|scree+|squeal|ee+ee+"}, {"magic", "shimmer|sparkle|twinkle|vworp|\\bglow"}, {"boing", "boi+n+g|sproi+n+g|bwoi+n+g"}, {"pop", "\\bpop\\b|\\bplip|\\bplink|\\bblop"},
    {"snap", "\\bsnap|\\bcra+ck|\\bsnik"}, {"heartbeat", "ba-?dump|bu-?dump|ba-?bump|lub-?dub|thump-?thump"}, {"fire", "\\bfoo+m|whoo+m|frooo+sh"}, {"rumble", "rumble|rmmbl|\\brrr+|tremble|\\bshake"}, {"crunch", "crunch|krunch|munch|chomp"}
  };

  /** The effect for these letters, when the assistant did not say which. */
  static String heard(String letters) {
    String t = letters.toLowerCase(java.util.Locale.US);
    for (String[] w : WORDS) if (Pattern.compile(w[1]).matcher(t).find()) return w[0];
    return Pattern.compile("[ou]{2,}|[ou]m+\\b").matcher(t).find() ? "thud" : "whoosh";
  }
}
