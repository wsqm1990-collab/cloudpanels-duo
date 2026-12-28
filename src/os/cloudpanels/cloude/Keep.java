package os.cloudpanels.cloude;

import android.content.*;
import android.util.Base64;
import java.security.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * How the tablet is shut, and what opens it. Neither the code nor the pattern is written down anywhere: only what comes out
 * of them, and there is no way back from it.
 */
public final class Keep {
  /** It never shuts; it opens with a slide; with figures; with a pattern. */
  public static final int OFF = 0, SLIDE = 1, CODE = 2, DRAW = 3;
  public static final int SHORT = 4, LONG = 8;
  /** So many tries before one has to wait. */
  private static final int FREE = 5;
  private static final long[] WAITS = {30000, 60000, 300000, 900000};
  public static final long DAY = 24 * 3600000L;
  private static final int ROUNDS = 1500;
  private static final SecureRandom luck = new SecureRandom();

  final SharedPreferences p;

  public Keep(Context c) {
    p = c.getApplicationContext().getSharedPreferences("tranca", Context.MODE_PRIVATE);
  }

  public int kind() {
    return p.getInt("jeito", OFF);
  }

  public boolean secret() {
    return kind() >= CODE;
  }

  /** How many figures the code has. */
  public int size() {
    return p.getInt("tamanho", SHORT);
  }

  // ---- How it looks and when it shuts -----------------------------------------------------------

  /** For how long the screen may be dark before it asks, in seconds. */
  public int delay() {
    return p.getInt("demora", 0);
  }

  public void delay(int seconds) {
    p.edit().putInt("demora", seconds).apply();
  }

  /** Which picture. */
  public int look() {
    return p.getInt("imagem", 0);
  }

  public void look(int n) {
    p.edit().putInt("imagem", n).apply();
  }

  /** What is told of the agenda: 0 nothing, 1 the hour, 2 also what it is. */
  public int tells() {
    return p.getInt("agenda", 1);
  }

  public void tells(int n) {
    p.edit().putInt("agenda", n).apply();
  }

  /** Whether the pattern shows on the screen as it is drawn. */
  public boolean trace() {
    return p.getBoolean("traco", true);
  }

  public void trace(boolean yes) {
    p.edit().putBoolean("traco", yes).apply();
  }

  // ---- What opens it ------------------------------------------------------------------------------

  /** Without anything to know. */
  public void plain(int kind) {
    p.edit().putInt("jeito", kind).remove("segredo").remove("sal").remove("tamanho").remove("reserva").remove("erros").remove("ate").remove("espera").remove("pedido").commit();
  }

  /** spare: the figures that also open it, for who forgets. Not on the main thread. */
  public void set(int kind, String secret, String spare) {
    byte[] b = new byte[16];
    luck.nextBytes(b);
    String salt = Base64.encodeToString(b, Base64.NO_WRAP);
    p.edit().putInt("jeito", kind).putString("sal", salt).putString("segredo", mix(secret, salt)).putInt("tamanho", secret.length()).putString("reserva", mix(spare, salt))
        .remove("erros").remove("ate").remove("espera").remove("pedido").commit();
  }

  /** Another spare one, for the code that there is. Not on the main thread. */
  public void spare(String spare) {
    p.edit().putString("reserva", mix(spare, p.getString("sal", ""))).commit();
  }

  /** Eight figures, for a picture taken with the phone. */
  public static String figures() {
    StringBuilder s = new StringBuilder();
    while (s.length() < 8) s.append(luck.nextInt(10));
    return s.toString();
  }

  /** Whether this opens it. Takes a moment: not on the main thread. */
  public boolean fits(String s, boolean spare) {
    String kept = p.getString(spare ? "reserva" : "segredo", "");
    return !kept.isEmpty() && MessageDigest.isEqual(kept.getBytes(), mix(s, p.getString("sal", "")).getBytes());
  }

  private static String mix(String s, String salt) {
    byte[] in = Base64.decode(salt, Base64.NO_WRAP);
    try {
      byte[] out = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(new PBEKeySpec(s.toCharArray(), in.length == 0 ? new byte[] {1} : in, ROUNDS, 160)).getEncoded();
      return Base64.encodeToString(out, Base64.NO_WRAP);
    } catch (GeneralSecurityException missing) {
      try {
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        byte[] b = (salt + s).getBytes();
        for (int i = 0; i < ROUNDS; i++) b = d.digest(b);
        return Base64.encodeToString(b, Base64.NO_WRAP);
      } catch (NoSuchAlgorithmException never) {
        throw new IllegalStateException(never);
      }
    }
  }

  // ---- Wrong ones -----------------------------------------------------------------------------------

  public void right() {
    if (p.contains("erros") || p.contains("pedido")) p.edit().remove("erros").remove("ate").remove("espera").remove("pedido").commit();
  }

  public void wrong() {
    int n = p.getInt("erros", 0) + 1;
    SharedPreferences.Editor e = p.edit().putInt("erros", n);
    if (n % FREE == 0) {
      long w = WAITS[Math.min(WAITS.length, n / FREE) - 1];
      e.putLong("ate", System.currentTimeMillis() + w).putLong("espera", w);
    }
    e.commit(); // Turning the tablet off does not bring the tries back.
  }

  /** How many tries there are before one has to wait. */
  public int tries() {
    return FREE - p.getInt("erros", 0) % FREE;
  }

  /** How long one has to wait before trying again. */
  public long pause() {
    long at = p.getLong("ate", 0), most = p.getLong("espera", 0), now = System.currentTimeMillis();
    if (at == 0) return 0;
    if (at - now > most) p.edit().putLong("ate", at = now + most).apply(); // The clock went back: a flat battery does that.
    return Math.max(0, at - now);
  }

  // ---- For who forgot everything --------------------------------------------------------------------

  /** From now it takes a day, in sight of everybody, and then it opens by itself. The right code calls it off. */
  public void ask() {
    p.edit().putLong("pedido", System.currentTimeMillis()).commit();
  }

  /** When it opens by itself. 0: nobody asked. */
  public long due() {
    long at = p.getLong("pedido", 0), now = System.currentTimeMillis();
    if (at == 0) return 0;
    if (at > now + 60000) p.edit().putLong("pedido", at = now).apply(); // The clock went back.
    return at + DAY;
  }

  public boolean ripe() {
    long at = due();
    return at > 0 && System.currentTimeMillis() >= at;
  }
}
