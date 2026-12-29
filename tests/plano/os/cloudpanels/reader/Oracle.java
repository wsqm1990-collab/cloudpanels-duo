package os.cloudpanels.reader;

import android.content.Context;
import org.json.*;

/** A IA de mentira: guarda o que lhe pediram e responde o que lhe deram. */
public final class Oracle {
  public static JSONObject asked;
  public static String answer;
  /** Quantas vezes ainda recusa o formato pedido. */
  public static int refuses;

  public static JSONObject ask(Context c, JSONObject body) throws Exception {
    asked = body;
    if (refuses-- > 0) throw new java.io.IOException("ia400");
    return new JSONObject().put("content", new JSONArray().put(new JSONObject().put("type", "text").put("text", answer)));
  }

  public static String text(JSONObject r) {
    return r.optJSONArray("content").optJSONObject(0).optString("text");
  }

  public static String trouble(Throwable e) {
    return String.valueOf(e.getMessage());
  }
}
