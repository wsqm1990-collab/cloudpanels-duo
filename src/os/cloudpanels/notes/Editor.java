package os.cloudpanels.notes;

import android.graphics.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** Writing something down in the agenda, and changing it later. */
final class Editor {
  static final int[] WARNS = {-1, 0, 5, 10, 15, 30, 60, 120, 1440, 2880};
  /** Without an hour it rings at nine in the morning. */
  static final int[] EARLY = {-1, 0, 1440, 2880};
  static final String[] EARLIER = {"Sem lembrete", "No dia, às 9 h", "1 dia antes, às 9 h", "2 dias antes, às 9 h"};
  static final String[] WARN = {"Sem lembrete", "Na hora", "5 minutos antes", "10 minutos antes", "15 minutos antes", "30 minutos antes", "1 hora antes", "2 horas antes", "1 dia antes", "2 dias antes"};
  private final Planner a;
  private final Kit k;
  private final Store store;
  private Store.Item i, old;
  private int seen;
  /** He chose the reminder himself. */
  private boolean asked;
  private Kit.Sheet s;
  private EditText name, note;
  private LinearLayout rest;

  Editor(Planner a) {
    this.a = a;
    k = a.k;
    store = a.store;
  }

  /** from: the minute that was touched. -1: he did not say. */
  void fresh(int day, int from) {
    i = new Store.Item();
    i.day = seen = day;
    i.color = a.p.getInt("agendaCor", Store.COLORS[0]);
    if (from >= 0) {
      i.warn = usual();
      i.from = from;
      i.to = Math.min(1439, from + 60);
    }
    show("Marcar");
    k.keyboard(name);
  }

  /** What was written with the pen: he looks at it before it is kept. */
  void read(Scribe.Read r, int day) {
    i = new Store.Item();
    i.day = seen = day;
    if (r.items.isEmpty()) {
      // Nothing for a day in it: the first line is what it is, and the others are its note.
      String[] l = r.text.split("\\s*\\n\\s*", 2);
      i.title = l[0].length() > 140 ? l[0].substring(0, 140) : l[0];
      if (l.length > 1) i.note = l[1];
    } else i = r.items.get(0);
    Pen.dress(a.p, i);
    show("Confira e salve");
  }

  /** The same, with this open already: what he wrote takes its place in it. */
  private void heard(Scribe.Read r) {
    if (r.items.size() > 1 && old == null) {
      s.close();
      a.wrote(r);
      return;
    }
    if (r.items.isEmpty()) name.setText(r.text.replaceAll("\\s*\\n\\s*", " "));
    else {
      Store.Item x = r.items.get(0);
      name.setText(x.title);
      i.day = x.day;
      if (x.from >= 0) {
        if (i.from < 0 && i.warn < 0 && old == null && !asked) i.warn = usual();
        i.from = x.from;
        i.to = x.to;
        i.warn = suits(i.warn, i.from);
      }
      if (x.repeat != 0) i.repeat = x.repeat;
      if (x.task) i.task = true;
      if (!x.note.isEmpty()) more(x.note);
    }
    name.setSelection(name.length());
    fill();
  }

  /** One more line in the note. */
  private void more(String text) {
    String now = note.getText().toString().trim();
    note.setText(now.isEmpty() ? text : now + "\n" + text);
    note.setSelection(note.length());
  }

  /** The field, and beside it the pen that writes in it. */
  private void field(EditText f, String name, Runnable pen) {
    LinearLayout r = k.row();
    r.setGravity(Gravity.TOP);
    k.add(r, f, 0, -2, 1);
    k.gap(r, 8);
    k.add(r, k.icon("pen", name, 22, Ink.SKY, 0x1c8fd3ff, pen), 48, 48);
    k.put(s.body, r);
  }

  void open(Store.Item item, int day) {
    old = item;
    seen = day;
    i = item.copy();
    show(item.task ? "Tarefa" : "Compromisso");
  }

  private void show(String title) {
    s = k.sheet(title).wide(540);
    name = k.field("O que é?", i.title, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 140);
    name.setSingleLine();
    name.setTextSize(18);
    field(name, "Escrever com a caneta o que é", () -> a.quill(i.day, "", this::heard, () -> k.keyboard(name)));
    k.gap(s.body, 12);
    rest = k.put(s.body, k.col());
    note = k.field("Anotação, endereço, telefone…", i.note, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 2000);
    note.setSingleLine(false);
    note.setMaxLines(5);
    k.gap(s.body, 12);
    field(note, "Escrever a anotação com a caneta", () -> a.quill(-1, "Anotação", r -> more(r.text), () -> k.keyboard(note)));
    k.gap(s.body, 14);
    LinearLayout r = k.row();
    if (old != null) {
      k.add(r, k.button("Apagar", "trash", Kit.DANGER, this::remove), 0, 50, 1);
      k.gap(r, 10);
    }
    k.add(r, k.button("Salvar", "check", Kit.MAIN, this::save), 0, 50, 1.4f);
    k.put(s.body, r);
    k.enter(name, this::save);
    fill();
    s.show();
  }

  private void fill() {
    rest.removeAllViews();
    LinearLayout r = k.row();
    k.add(r, k.tabs(new String[] {"Compromisso", "Tarefa"}, null, i.task ? 1 : 0, n -> {
      i.task = n == 1;
      fill();
    }), -2, -2);
    k.push(r);
    for (int c : Store.COLORS) {
      FrameLayout f = new FrameLayout(a);
      View v = new View(a);
      v.setBackground(Ink.box(k.density, c, 11, i.color == c ? 0xffffffff : 0));
      f.addView(v, new FrameLayout.LayoutParams(k.dp(i.color == c ? 24 : 18), k.dp(i.color == c ? 24 : 18), Gravity.CENTER));
      f.setContentDescription("Cor");
      k.act(f, () -> {
        i.color = c;
        fill();
      });
      if (k.width() >= 460) k.add(r, f, 27, 42);
    }
    k.put(rest, r);
    k.gap(rest, 12);
    LinearLayout d = k.row();
    k.add(d, k.select(Agenda.big(Days.near(i.day)) + (Math.abs(i.day - Days.today()) < 7 ? "  ·  " + Days.date(i.day)[2] + "/" + Days.date(i.day)[1] : ""), () -> pick(k, i.day, x -> {
      if (i.last > i.day) i.last += x - i.day;
      i.day = x;
      fill();
    })), 0, 44, 1.5f);
    k.gap(d, 8);
    k.add(d, k.select(i.from < 0 ? "Dia inteiro" : Days.hour(i.from), () -> clock(k, "Começa às", i.from, true, x -> {
      int long_ = i.to > i.from && i.from >= 0 ? i.to - i.from : 60;
      // What he usually asks for, as soon as there is an hour; and without one, only whole days count.
      if (i.from < 0 && x >= 0 && i.warn < 0 && old == null && !asked) i.warn = usual();
      i.warn = suits(i.warn, x);
      i.from = x;
      i.to = x < 0 ? -1 : Math.min(1439, x + long_);
      fill();
    })), 0, 44, 1.1f);
    if (i.from >= 0 && !i.task) {
      k.gap(d, 8);
      k.add(d, k.select("até " + Days.hour(i.to), () -> clock(k, "Termina às", i.to, false, x -> {
        i.to = x > i.from ? x : Math.min(1439, i.from + 30);
        fill();
      })), 0, 44, 1.1f);
    }
    k.put(rest, d);
    k.gap(rest, 9);
    LinearLayout q = k.row();
    k.add(q, k.select(Store.REPEATS[i.repeat], () -> k.choose("Repetir", Arrays.asList(Store.REPEATS), i.repeat, n -> {
      i.repeat = n;
      i.until = 0;
      if (n != 0) i.last = 0;
      fill();
    })), 0, 44, 1);
    k.gap(q, 8);
    k.add(q, warn(k, i.warn, i.from, n -> {
      i.warn = n;
      asked = true;
      fill();
    }), 0, 44, 1);
    k.put(rest, q);
    if (i.repeat != 0) {
      k.gap(rest, 9);
      k.put(rest, k.select(i.until == 0 ? "Repete sem data para acabar" : "Repete até " + Days.near(i.until), () -> {
        if (i.until != 0) {
          i.until = 0;
          fill();
        } else pick(k, i.day + 30, x -> {
          i.until = Math.max(i.day, x);
          fill();
        });
      }));
    } else if (i.from < 0 && !i.task) {
      k.gap(rest, 9);
      k.put(rest, k.select(i.last > i.day ? "Vai até " + Days.near(i.last) : "Só um dia", () -> pick(k, Math.max(i.day, i.last), x -> {
        i.last = x > i.day ? x : 0;
        fill();
      })));
    }
    if (i.warn >= 0) {
      k.gap(rest, 4);
      k.setting(rest, null, "Tocar como despertador", "Toca até alguém desligar, mesmo com a tela apagada.", k.flip("Tocar como despertador", i.loud, yes -> i.loud = yes));
    }
    s.fit();
  }

  /** What he chose the last time; half an hour before, until he chooses. */
  private int usual() {
    return a.p.getInt("agendaAviso", 30);
  }

  /** The reminder that stays when the hour comes or goes. */
  static int suits(int warn, int from) {
    return from < 0 && warn > 0 && warn < 1440 ? 0 : warn;
  }

  /** How long before it is remembered. */
  static View warn(Kit k, int warn, int from, Day then) {
    int[] when = from < 0 ? EARLY : WARNS;
    String[] said = from < 0 ? EARLIER : WARN;
    int at = warn < 0 ? 0 : 1;
    for (int n = 0; n < when.length; n++) if (when[n] == warn) at = n;
    int now = at;
    return k.select(said[at], () -> k.choose("Lembrar", Arrays.asList(said), now, n -> then.is(when[n])));
  }

  private void save() {
    String t = name.getText().toString().trim();
    if (t.isEmpty()) {
      k.toast("Escreva o que é.");
      return;
    }
    i.title = t;
    i.note = note.getText().toString().trim();
    a.p.edit().putInt("agendaCor", i.color).apply();
    if (i.from >= 0) a.p.edit().putInt("agendaAviso", i.warn).apply();
    s.close();
    if (old == null) {
      store.items.add(i);
      done();
      return;
    }
    if (old.repeat == 0) {
      put(old, i);
      done();
      return;
    }
    Kit.Sheet q = k.sheet("Isto se repete");
    q.say("Mudar só " + Days.near(seen) + " ou todas as vezes?");
    q.go("Todas as vezes", null, Kit.MAIN, () -> {
      // The day that was open is not where it starts.
      if (i.day == seen || i.day == old.day) i.day = old.day;
      put(old, i);
      done();
    });
    q.go("Só desta vez", null, Kit.SECOND, () -> {
      old.skip.add(seen);
      if (i.day == old.day) i.day = seen;
      i.repeat = Store.ONCE;
      i.until = 0;
      store.items.add(i);
      done();
    });
    q.show();
  }

  private static void put(Store.Item to, Store.Item from) {
    to.title = from.title;
    to.note = from.note;
    to.day = from.day;
    to.last = from.last;
    to.from = from.from;
    to.to = from.to;
    to.repeat = from.repeat;
    to.until = from.until;
    to.color = from.color;
    to.warn = from.warn;
    to.loud = from.loud;
    to.task = from.task;
  }

  private void done() {
    store.changed();
  }

  private void remove() {
    s.close();
    if (old.repeat == 0) {
      k.confirm("Apagar “" + old.title + "”?", "Não dá para trazer de volta.", "Apagar", Kit.DANGER, () -> {
        store.items.remove(old);
        store.changed();
      });
      return;
    }
    Kit.Sheet q = k.sheet("Apagar “" + old.title + "”");
    q.go("Só " + Days.near(seen), null, Kit.SECOND, () -> {
      old.skip.add(seen);
      store.changed();
    });
    if (seen > old.day) q.go("Deste dia em diante", null, Kit.SECOND, () -> {
      old.until = seen - 1;
      store.changed();
    });
    q.go("Todas as vezes", "trash", Kit.DANGER, () -> {
      store.items.remove(old);
      store.changed();
    });
    q.show();
  }

  // ---- Choosing a day, and an hour --------------------------------------------------------------------------

  interface Day {
    void is(int d);
  }

  static void pick(Kit k, int now, Day then) {
    Kit.Sheet s = k.sheet(null).wide(400);
    int[] at = {now};
    int[] d = Days.date(now);
    int[] m = {d[0], d[1]};
    LinearLayout in = k.put(s.body, k.col());
    Runnable[] fill = new Runnable[1];
    fill[0] = () -> {
      in.removeAllViews();
      LinearLayout h = k.row();
      k.add(h, k.icon("previous", "Mês anterior", 20, Ink.TEXT, 0, () -> {
        m[1]--;
        if (m[1] < 1) {
          m[1] = 12;
          m[0]--;
        }
        fill[0].run();
      }), 44, 44);
      TextView t = k.strong(Agenda.big(Days.MONTHS[m[1] - 1]) + " de " + m[0], 17, Ink.TEXT);
      t.setGravity(Gravity.CENTER);
      k.add(h, t, 0, -2, 1);
      k.add(h, k.icon("next", "Próximo mês", 20, Ink.TEXT, 0, () -> {
        m[1]++;
        if (m[1] > 12) {
          m[1] = 1;
          m[0]++;
        }
        fill[0].run();
      }), 44, 44);
      k.put(in, h);
      k.gap(in, 6);
      LinearLayout w = k.row();
      for (int i = 0; i < 7; i++) {
        TextView x = k.text(Days.SHORT[i], 12, Ink.DIM);
        x.setGravity(Gravity.CENTER);
        k.add(w, x, 0, 24, 1);
      }
      k.put(in, w);
      int first = Days.of(m[0], m[1], 1), start = first - Days.week(first), n = Days.month(m[0], m[1]);
      for (int y = 0; y < 6; y++) {
        LinearLayout r = k.row();
        for (int x = 0; x < 7; x++) {
          int day = start + y * 7 + x;
          boolean mine = day >= first && day < first + n, on = day == at[0], today = day == Days.today();
          TextView c = k.strong(mine ? "" + (day - first + 1) : "", 15.5f, on ? Ink.ONLIME : today ? Ink.SKY : Days.holiday(day) != null || x == 0 ? 0xffff9f8f : Ink.TEXT);
          c.setGravity(Gravity.CENTER);
          if (mine) {
            c.setBackground(Ink.touch(k.density, on ? Ink.SKY : 0x00101010, 21, today && !on ? 0x668fd3ff : 0));
            c.setContentDescription(Days.whole(day));
            k.act(c, () -> {
              s.close();
              then.is(day);
            });
          }
          k.add(r, c, 0, 42, 1);
        }
        k.put(in, r);
      }
    };
    fill[0].run();
    k.gap(s.body, 8);
    LinearLayout r = k.row();
    int t = Days.today();
    Object[][] quick = {{"Hoje", t}, {"Amanhã", t + 1}, {"Segunda", t + (8 - Days.week(t)) % 7 + ((8 - Days.week(t)) % 7 == 0 ? 7 : 0)}};
    for (int i = 0; i < 3; i++) {
      int day = (Integer) quick[i][1];
      if (i > 0) k.gap(r, 8);
      k.add(r, k.button((String) quick[i][0], Kit.SECOND, () -> {
        s.close();
        then.is(day);
      }), 0, 44, 1);
    }
    k.put(s.body, r);
    s.show();
  }

  /** The hours and the minutes, all in sight: two touches. */
  static void clock(Kit k, String title, int now, boolean whole, Day then) {
    Kit.Sheet s = k.sheet(title).wide(430);
    int[] at = {now < 0 ? -1 : now / 60, now < 0 ? 0 : now % 60};
    LinearLayout in = k.put(s.body, k.col());
    Runnable[] fill = new Runnable[1];
    fill[0] = () -> {
      in.removeAllViews();
      TextView big = k.title(at[0] < 0 ? "––:––" : Days.hour(at[0] * 60 + at[1]), 40);
      big.setGravity(Gravity.CENTER);
      big.setTextColor(at[0] < 0 ? Ink.DIM : Ink.SKY);
      k.put(in, big);
      k.gap(in, 12);
      cells(k, in, 24, 6, 1, at[0], n -> {
        at[0] = n;
        fill[0].run();
      });
      k.gap(in, 12);
      cells(k, in, 12, 6, 5, at[1], n -> {
        at[1] = n;
        if (at[0] < 0) at[0] = 9;
        fill[0].run();
      });
    };
    fill[0].run();
    k.gap(s.body, 12);
    LinearLayout r = k.row();
    if (whole) {
      k.add(r, k.button("Dia inteiro", Kit.SECOND, () -> {
        s.close();
        then.is(-1);
      }), 0, 48, 1);
      k.gap(r, 10);
    }
    k.add(r, k.button("Pronto", "check", Kit.MAIN, () -> {
      s.close();
      if (at[0] >= 0) then.is(at[0] * 60 + at[1]);
    }), 0, 48, 1);
    k.put(s.body, r);
    s.show();
  }

  private static void cells(Kit k, LinearLayout in, int many, int columns, int step, int now, Day then) {
    LinearLayout r = null;
    for (int i = 0; i < many; i++) {
      int n = i * step;
      if (i % columns == 0) {
        if (r != null) k.gap(in, 5);
        k.put(in, r = k.row());
      } else k.gap(r, 5);
      boolean on = n == now;
      TextView t = k.strong(String.format(Locale.US, "%02d", n), 15.5f, on ? Ink.ONLIME : Ink.TEXT);
      t.setGravity(Gravity.CENTER);
      t.setBackground(Ink.touch(k.density, on ? Ink.SKY : step == 1 && (n < 6 || n > 21) ? 0xff121a25 : 0xff1d2a3a, 9, 0));
      t.setContentDescription((step == 1 ? "Hora " : "Minuto ") + n);
      k.act(t, () -> then.is(n));
      k.add(r, t, 0, 40, 1);
    }
  }
}
