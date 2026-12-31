package os.cloudpanels.reader;

import android.content.*;
import java.io.*;
import java.net.*;
import java.util.*;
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
    return send(c, model -> Collections.<Object>singletonList(body.put("model", model).toString().getBytes("UTF-8")));
  }

  /** What goes, for each model that is tried: bytes, and files that go as letters. */
  private interface Body {
    List<Object> of(String model) throws Exception;
  }

  private static long size(List<Object> all) {
    long n = 0;
    for (Object x : all) n += x instanceof File ? (((File) x).length() + 2) / 3 * 4 : ((byte[]) x).length;
    return n;
  }

  private static void pour(File f, OutputStream out) throws IOException {
    byte[] b = new byte[3 * 8192];
    long left = f.length();
    try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
      while (left > 0) {
        int n = (int) Math.min(b.length, left);
        in.readFully(b, 0, n);
        out.write(android.util.Base64.encode(b, 0, n, android.util.Base64.NO_WRAP));
        left -= n;
      }
    }
  }

  private static JSONObject send(Context c, Body body) throws Exception {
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
      List<Object> all = body.of(MODELS[i]);
      long size = size(all);
      for (int again = 0; again < 3; again++) {
        HttpURLConnection h = Net.oracle();
        try {
          h.setRequestProperty("x-api-key", key);
          h.setFixedLengthStreamingMode(size);
          try (OutputStream out = h.getOutputStream()) {
            for (Object x : all) {
              if (x instanceof File) pour((File) x, out);
              else out.write((byte[]) x);
            }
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

  /**
   * What is said of some pictures. parts: words, and the files of the pictures, in the order they go. They are many, and large: they are
   * never all in the memory, and go from the card straight to the internet. Not on the main thread.
   */
  static String look(Context c, String system, List<Object> parts) throws Exception {
    final String open = "{\"type\":\"image\",\"source\":{\"type\":\"base64\",\"media_type\":\"image/jpeg\",\"data\":\"", shut = "\"}}";
    StringBuilder s = new StringBuilder("{\"max_tokens\":8000,\"system\":").append(JSONObject.quote(system)).append(",\"messages\":[{\"role\":\"user\",\"content\":[");
    final List<Object> out = new ArrayList<>();
    for (int i = 0; i < parts.size(); i++) {
      if (i > 0) s.append(',');
      if (parts.get(i) instanceof File) {
        out.add(s.append(open).toString().getBytes("UTF-8"));
        out.add(parts.get(i));
        s = new StringBuilder(shut);
      } else s.append("{\"type\":\"text\",\"text\":").append(JSONObject.quote((String) parts.get(i))).append('}');
    }
    s.append("]}],\"model\":");
    out.add(s.toString().getBytes("UTF-8"));
    return text(send(c, model -> {
      List<Object> all = new ArrayList<>(out);
      all.add((JSONObject.quote(model) + "}").getBytes("UTF-8"));
      return all;
    }));
  }

  /**
   * An answer that comes as a form filled in: what is in it, by its fields. searches: how many times it may look on the web before. effort:
   * how much it thinks. Not on the main thread.
   */
  public static JSONObject form(Context c, String system, String text, JSONObject form, int searches, String effort) throws Exception {
    JSONArray turns = new JSONArray().put(new JSONObject().put("role", "user").put("content", text));
    String name = form.getString("name");
    boolean web = searches > 0;
    for (int round = 0; round < 7; round++) {
      JSONArray tools = new JSONArray().put(form);
      if (web) tools.put(new JSONObject().put("type", "web_search_20250305").put("name", "web_search").put("max_uses", searches));
      JSONObject body = new JSONObject().put("max_tokens", 6000).put("system", system).put("messages", turns).put("tools", tools);
      // Without a search there is only one thing to do; with one, it chooses when.
      if (!web) body.put("tool_choice", new JSONObject().put("type", "tool").put("name", name));
      if (effort != null) body.put("output_config", new JSONObject().put("effort", effort));
      JSONObject reply;
      try {
        reply = ask(c, body);
      } catch (IOException e) {
        // An account that can not search, or a model that does not know how much to think: without that.
        if (!"ia400".equals(e.getMessage()) || !web && effort == null) throw e;
        if (effort != null) effort = null;
        else web = false;
        continue;
      }
      JSONArray content = reply.optJSONArray("content");
      if (content == null || content.length() == 0) break;
      for (int i = 0; i < content.length(); i++) {
        JSONObject b = content.optJSONObject(i);
        if (b != null && "tool_use".equals(b.optString("type")) && name.equals(b.optString("name")) && b.optJSONObject("input") != null) return b.getJSONObject("input");
      }
      turns.put(new JSONObject().put("role", "assistant").put("content", content));
      if (!"pause_turn".equals(reply.optString("stop_reason"))) turns.put(new JSONObject().put("role", "user").put("content", "Call " + name + " now, with everything."));
    }
    throw new IOException("format");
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
