package android.content;

import java.util.*;

public class SharedPreferences {
  final Map<String, Object> m = new HashMap<>();

  public String getString(String k, String d) {
    return m.containsKey(k) ? (String) m.get(k) : d;
  }

  public int getInt(String k, int d) {
    return m.containsKey(k) ? (Integer) m.get(k) : d;
  }

  public boolean getBoolean(String k, boolean d) {
    return m.containsKey(k) ? (Boolean) m.get(k) : d;
  }

  public boolean contains(String k) {
    return m.containsKey(k);
  }

  public Map<String, ?> getAll() {
    return m;
  }

  public Editor edit() {
    return new Editor();
  }

  public class Editor {
    public Editor putString(String k, String v) {
      m.put(k, v);
      return this;
    }

    public Editor putInt(String k, int v) {
      m.put(k, v);
      return this;
    }

    public Editor putBoolean(String k, boolean v) {
      m.put(k, v);
      return this;
    }

    public Editor clear() {
      m.clear();
      return this;
    }

    public Editor remove(String k) {
      m.remove(k);
      return this;
    }

    public boolean commit() {
      return true;
    }

    public void apply() {}
  }
}
