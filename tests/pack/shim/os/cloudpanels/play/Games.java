package os.cloudpanels.play;

import java.io.*;
import java.util.*;

/** A estante, só com o que quem traz os jogos pede dela. */
final class Games {
  final android.content.Context app;
  final Map<String, Game> all = new LinkedHashMap<>();

  Games(android.content.Context c) {
    app = c;
  }

  static Games one;

  static Games of(android.content.Context c) {
    return one;
  }

  void save() {}

  synchronized int add(Collection<Game> some) {
    for (Game g : some) all.put(g.id, g);
    return some.size();
  }

  synchronized Game get(String id) {
    return all.get(id);
  }

  static byte[] read(File f) {
    try {
      return !f.isFile() || f.length() == 0 ? null : java.nio.file.Files.readAllBytes(f.toPath());
    } catch (IOException e) {
      return null;
    }
  }

  static void wipe(File f) {
    File[] in = f.listFiles();
    if (in != null) for (File x : in) wipe(x);
    f.delete();
  }
}
