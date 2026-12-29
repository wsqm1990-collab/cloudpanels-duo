package os.cloudpanels.play;

import java.io.*;
import java.util.*;
import os.cloudpanels.reader.*;

/** Obedece ao roteiro longe.mjs: a lista dos jogos do MEGA, um olhar por dentro de cada um, e trazer. Uso: Longe pasta e-mail senha */
public class Longe {
  private static final Map<String, Depot.Item> tudo = new HashMap<>();

  private static String linha(Depot.Item i) {
    tudo.put(i.name, i);
    return i.name + "|" + Hint.title(i.name, i.place) + "|" + i.hint + "|" + i.why + "|" + i.files().size();
  }

  private static String lista(List<Depot.Item> l) {
    StringBuilder s = new StringBuilder();
    for (Depot.Item i : l) s.append(s.length() > 0 ? ";" : "").append(linha(i));
    return s.toString();
  }

  public static void main(String[] a) throws Exception {
    File dir = new File(a[0]);
    android.content.Context c = new android.content.Context(new File(dir, "app"));
    Games.one = new Games(c);
    Box.room = c.getCacheDir();
    new File(dir, "cofre").mkdirs();
    Porta.abre(new File(dir, "cofre"), a[1], a[2]);
    BufferedReader in = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
    PrintStream out = new PrintStream(System.out, true, "UTF-8");
    out.println("dentro");
    for (String l; (l = in.readLine()) != null; ) {
      String[] q = l.split("\t");
      String r;
      try {
        switch (q[0]) {
          case "mine": {
            Depot.Found f = Depot.mine(c);
            r = f.who + "\t" + lista(f.games) + "\t" + lista(f.doubts) + "\t" + lista(f.shut);
            break;
          }
          case "link": {
            Depot.Found f = Depot.link(q[1]);
            r = lista(f.games) + "\t" + lista(f.doubts) + "\t" + lista(f.shut);
            break;
          }
          case "peek": {
            Depot.Item i = tudo.get(q[1]);
            Peek p = Peek.at(i, null);
            p.keep(c, i, null);
            Peek had = Peek.had(c, i);
            r = p.what() + "\t" + p.why + "\t" + p.size + "\t" + (had != null && had.what().equals(p.what()));
            break;
          }
          case "bring": {
            List<Depot.Item> some = new ArrayList<>();
            for (int n = 1; n < q.length; n++) some.add(tudo.get(q[n]));
            Set<String> antes = new HashSet<>(Games.one.all.keySet());
            Carrier.failed = 0;
            Carrier.add(c, some);
            while (Carrier.on()) Thread.sleep(20);
            StringBuilder s = new StringBuilder();
            for (Game g : new ArrayList<>(Games.one.all.values()))
              if (!antes.contains(g.id)) {
                boolean abre = g.machine == Machine.PS1 ? g.discs != null ? tem(g.discs) : tem(g.path) : new File(g.path).length() == g.size;
                s.append(s.length() > 0 ? ";" : "").append(g.machine.id).append('|').append(g.title).append('|').append(g.discs == null ? 1 : g.discs.length).append('|').append(new File(g.path).getName()).append('|').append(abre ? "abre" : "NAO ABRE");
              }
            StringBuilder ja = new StringBuilder();
            for (Depot.Item i : some) ja.append(Carrier.has(Games.one, i) ? "s" : "n");
            r = s + "\t" + Carrier.failed + "\t" + Carrier.why + "\t" + ja;
            break;
          }
          case "tree": {
            StringBuilder s = new StringBuilder();
            anda(new File(dir, "app/cartao/Jogos"), "", s);
            r = s.toString();
            break;
          }
          default:
            return;
        }
      } catch (Throwable e) {
        e.printStackTrace();
        r = "ERRO\t" + e;
      }
      out.println(r.replace('\n', ' '));
    }
  }

  /** Se os arquivos estão lá, e o que a lista chama também. */
  private static boolean tem(String... discos) {
    for (File f : Disc.files(discos)) if (!f.isFile() && !f.getName().matches(".*\\.(mds|sub|sbi)")) return false;
    for (String d : discos) {
      List<String> l = d.endsWith(".cue") ? Disc.called(new File(d)) : null;
      if (l != null && (l.isEmpty() || !Disc.ours(new File(new File(d).getParentFile(), l.get(0)))) || l == null && !Disc.ours(new File(d))) return false;
    }
    return true;
  }

  private static void anda(File d, String way, StringBuilder s) {
    File[] l = d.listFiles();
    if (l == null) return;
    Arrays.sort(l);
    for (File f : l) if (f.isDirectory()) anda(f, way + f.getName() + "/", s);
    else if (!f.getName().equals(".de")) s.append(s.length() > 0 ? ";" : "").append(way).append(f.getName());
  }
}
