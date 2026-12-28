package os.cloudpanels.reader;

import android.content.*;
import java.io.*;
import java.net.*;
import javax.net.ssl.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/**
 * Talks to Claude with his own key, as CloudPanels does on the iPad. The key stays locked on this
 * tablet and goes nowhere but to Anthropic.
 */
public final class Oracle {
  /** The same one as on the iPad, and the ones after it, should it be retired. */
  private static final String[] MODELS = {"claude-sonnet-5-5", "claude-sonnet-5-6"};

  private Oracle() {}

  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("assistente", Context.MODE_PRIVATE);
  }

  public static boolean on(Context c) {
    return prefs(c).contains("chave");
  }

  static boolean good(String key) {
    return key.matches("sk-ant-[A-Za-z0-9_-]{20,300}");
  }

  /** Not on the main thread. */
  static void key(Context c, String key) throws Exception {
    prefs(c).edit().putString("chave", Vault.lockText(c, key.getBytes("UTF-8"))).commit();
  }

  static void forget(Context c) {
    prefs(c).edit().remove("chave").apply();
  }

  /** Not on the main thread. body: without the model. */
  public static JSONObject ask(Context c, JSONObject body) throws Exception {
    String box = prefs(c).getString("chave", "");
    if (box.isEmpty()) throw new IOException("ia-sem-chave");
    String key;
    try {
      key = new String(Vault.unlockText(c, box), "UTF-8");
    } catch (Exception e) {
      throw new IOException("ia-cofre");
    }
    SecureNet.init(c);
    IOException last = null;
    int from = Math.min(MODELS.length - 1, prefs(c).getInt("modelo", 0));
    for (int i = from; i < MODELS.length; i++) {
      body.put("model", MODELS[i]);
      for (int again = 0; again < 3; again++) {
        HttpURLConnection h = Net.oracle();
        try {
          h.setRequestProperty("x-api-key", key);
          byte[] data = body.toString().getBytes("UTF-8");
          h.setFixedLengthStreamingMode(data.length);
          try (OutputStream out = h.getOutputStream()) {
            out.write(data);
          }
          int code = h.getResponseCode();
          if (code == 200) {
            if (i != from) prefs(c).edit().putInt("modelo", i).apply();
            return new JSONObject(new String(ArchiveIndex.read(h.getInputStream(), 6 * ArchiveIndex.MB), "UTF-8"));
          }
          InputStream err = h.getErrorStream();
          String said = err == null ? "" : new String(ArchiveIndex.read(err, 65536), "UTF-8");
          last = new IOException("ia" + code + (said.contains("credit balance") ? "-credito" : ""));
          if (code == 404) break; // Not that model any more: the next one.
          if (code != 429 && code != 529 && code < 500) throw last;
        } finally {
          h.disconnect();
        }
        Thread.sleep(2500L << again);
      }
    }
    throw last == null ? new IOException("ia") : last;
  }

  public static String text(JSONObject reply) {
    StringBuilder s = new StringBuilder();
    JSONArray all = reply.optJSONArray("content");
    for (int i = 0; all != null && i < all.length(); i++) {
      JSONObject b = all.optJSONObject(i);
      if (b != null && "text".equals(b.optString("type"))) s.append(b.optString("text"));
    }
    return s.toString();
  }

  public static String trouble(Throwable e) {
    String m = String.valueOf(e.getMessage());
    if (m.equals("ia-sem-chave")) return T.s("The AI key is missing. Save yours on the Assistant tab.");
    if (m.equals("ia-cofre")) return T.s("Android deleted the saved key, because the screen lock changed. Save your key again.");
    if (m.endsWith("-credito")) return T.s("The AI account is out of credit. Add credit at console.anthropic.com, under Billing.");
    if (m.equals("ia401") || m.equals("ia403")) return T.s("The AI key was not accepted. Check that you copied the whole key.");
    if (m.equals("ia429")) return T.s("Many requests in a row. Wait a minute and try again.");
    if (m.startsWith("ia5")) return T.s("The AI is busy now. Try again in a minute.");
    if (m.startsWith("ia4")) return T.s("The AI did not accept this request ({0}).", m);
    if (e instanceof SSLException) return T.s("The secure connection failed. Check the tablet's date and time and the Wi-Fi.");
    if (Net.offline(e)) return T.s("No answer from the internet. Check the tablet's Wi-Fi.");
    return T.s("The answer came in an unexpected way. Try again.");
  }
}
