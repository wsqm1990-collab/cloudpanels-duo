package os.cloudpanels.reader;

import java.io.*;
import org.json.*;

/**
 * Goes through MEGA's answer as it arrives, one thing at a time: the list of a whole account, with everything
 * that is not a comic, would not fit in this memory at once.
 */
final class Peel {
  interface Found {
    /** One of the many of the long list. */
    void one(JSONObject o) throws Exception;

    /** Anything else of the answer. Only the short ones are given: value is null when it was too long. */
    void other(String name, Object value) throws Exception;
  }

  private static final int LONG = 1 << 20;
  private final java.io.Reader in;
  private final char[] buf = new char[16384];
  private int at, end;
  private final StringBuilder text = new StringBuilder();

  private Peel(InputStream in) throws IOException {
    this.in = new InputStreamReader(in, "UTF-8");
  }

  /** many: the name of the long list. Gives back the number, when the answer is only one, or null. */
  static Integer walk(InputStream in, String many, Found f) throws Exception {
    return new Peel(in).all(many, f);
  }

  private int see() throws IOException {
    if (at == end) {
      end = in.read(buf, 0, buf.length);
      at = 0;
      if (end <= 0) {
        end = 0;
        return -1;
      }
    }
    return buf[at];
  }

  private int skip() throws IOException {
    int c;
    while ((c = see()) == ' ' || c == '\n' || c == '\r' || c == '\t') at++;
    return c;
  }

  private int take() throws IOException {
    int c = see();
    if (c < 0) throw new EOFException();
    at++;
    return c;
  }

  private void must(char c) throws IOException {
    if (skip() != c) throw new IOException("mega");
    at++;
  }

  private Integer all(String many, Found f) throws Exception {
    int c = skip();
    if (c == '[') {
      at++;
      c = skip();
    }
    if (c == '-' || c >= '0' && c <= '9') {
      value(64);
      return Integer.valueOf(text.toString().trim());
    }
    must('{');
    if (skip() == '}') return null;
    while (true) {
      if (skip() != '"') throw new IOException("mega");
      value(256);
      String name = (String) new JSONTokener(text.toString()).nextValue();
      must(':');
      if (name.equals(many) && skip() == '[') {
        at++;
        if (skip() == ']') at++;
        else
          while (true) {
            if (value(LONG) && text.charAt(0) == '{') f.one(new JSONObject(text.toString()));
            int next = skip();
            at++;
            if (next == ']') break;
            if (next != ',') throw new IOException("mega");
          }
      } else f.other(name, value(LONG) ? new JSONTokener(text.toString()).nextValue() : null);
      int next = skip();
      at++;
      if (next == '}') return null;
      if (next != ',') throw new IOException("mega");
    }
  }

  /** Copies the next value as it is written. False: it went past the limit, and only its end was looked for. */
  private boolean value(int most) throws IOException {
    text.setLength(0);
    int depth = 0, c = skip();
    boolean plain = c != '{' && c != '[' && c != '"', kept = true;
    while (true) {
      if (plain) {
        c = see();
        if (c < 0 || c == ',' || c == '}' || c == ']' || c == ':') return kept;
        at++;
        if (kept) text.append((char) c);
      } else {
        c = take();
        if (kept) text.append((char) c);
        if (c == '"') {
          while ((c = take()) != '"') {
            if (kept) text.append((char) c);
            if (c == '\\') {
              c = take();
              if (kept) text.append((char) c);
            }
            if (text.length() > most) {
              kept = false;
              text.setLength(0);
            }
          }
          if (kept) text.append('"');
          if (depth == 0) return kept;
        } else if (c == '{' || c == '[') {
          if (++depth > 40) throw new IOException("mega");
        } else if ((c == '}' || c == ']') && --depth == 0) return kept;
      }
      if (text.length() > most) {
        kept = false;
        text.setLength(0);
      }
    }
  }
}
