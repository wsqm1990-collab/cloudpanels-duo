package os.cloudpanels.reader;

import java.util.*;
import java.util.regex.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/**
 * Who is who in a comic: what is asked of the assistant about the names in a balloon, and what is made of its answers. The names on a page
 * are asked once, with its words only. The card of a name says who or what it is, where it comes from, and what happened in EARLIER
 * stories that made it matter in this one: never what happens in the comic being read, nor what comes after it. It is how CloudPanels does it.
 */
final class Folk {
  static final int VERSION = 1;
  private static final List<String> KINDS = Arrays.asList("character", "team", "place", "object", "event", "other");

  private Folk() {}

  static String clean(Object value, int max) {
    String s = value == null || value == JSONObject.NULL ? "" : String.valueOf(value).replaceAll("[\\x00-\\x1f]", " ").replaceAll("\\s+", " ").trim();
    return s.length() > max ? s.substring(0, max).trim() : s;
  }

  /** Without the marks of a text that is dressed up. */
  static String prose(Object value, int max) {
    return value == null ? "" : clean(String.valueOf(value).replaceAll("\\[([^\\[\\]]*)\\]\\(https?://[^)]*\\)", "$1").replaceAll("\\*\\*|__|`", ""), max);
  }

  private static JSONArray list(JSONObject o, String key) {
    JSONArray l = o == null ? null : o.optJSONArray(key);
    return l == null ? new JSONArray() : l;
  }

  // ---- The names on a page ----------------------------------------------------------------------------------

  static String namesPrompt() {
    return "You find the names in the balloons of a comic book page, for a reader who may not know who or what they are.\n"
        + "You get the comic and the numbered lines of the page: who says each one, and its words.\n"
        + "Reply with JSON only (no other text, no code fence), in this shape:\n"
        + "{\"names\":[{\"line\":1,\"name\":\"Chuck\",\"who\":\"Professor X (Charles Xavier)\",\"kind\":\"character\",\"wiki\":\"Professor X\"}],\"speakers\":[{\"name\":\"Cyclops\",\"who\":\"Cyclops (Scott Summers)\",\"kind\":\"character\",\"wiki\":\"Cyclops (Marvel Comics)\"}]}\n"
        + "names: the names mentioned in each line.\n"
        + "- name: as it is written in the line, in normal case, without the possessive 's.\n"
        + "- who: who or what it is, by the name it is best known by in this comic's universe, with the real name or code name in brackets when the reader can already know it. Nicknames, surnames and first names count (\"Chuck\", \"Summers\", \"Hank\"). When you are not sure, repeat the name as written: never guess.\n"
        + "- The reader is in the middle of this comic: when who someone really is, or another name of theirs, only comes out in this comic or in a later one, who is just the name as written, with no hint, and add \"secret\":true to it. Only then.\n"
        + "- kind: one of character, team, place, object, event, other.\n"
        + "- wiki: the title of the English Wikipedia article about it: its own (\"Gwen Stacy\"), or the list it is in (\"List of One Piece characters\"). The reader does not see it, so here any name may be used. Empty when you do not know of one.\n"
        + "- Include characters, teams and organisations, fictional places and planets, named objects, weapons and powers, and past stories or events called by their name.\n"
        + "- Leave out common words, forms of address without a name (sir, doctor, mom), exclamations (God, Jeez), brands, real cities and countries, days and months.\n"
        + "- Each name once per line, at most 6 per line.\n"
        + "speakers: only the people speaking on this page who have a name (Cyclops; not \"old man\", \"soldier\" or \"narrator\"), with name spelled exactly as given.\n"
        + "No names at all: {\"names\":[],\"speakers\":[]}.";
  }

  /** What a panel shows, told for who is not looking: see Script. */
  static boolean scene(JSONObject line) {
    return "scene".equals(line.optString("kind"));
  }

  /** Whether somebody says it: not a noise, nor what a panel shows. */
  static boolean spoken(JSONObject l) {
    return l != null && !"sfx".equals(l.optString("kind")) && !scene(l) && !l.optString("text").trim().isEmpty();
  }

  private static final Pattern TELLER = Pattern.compile("^(?:narrat(?:or|eur|ore)|narrador|erzähler)$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

  private static String says(JSONObject l) {
    String who = clean(l.optString("speaker"), 80);
    return "caption".equals(l.optString("kind")) && (who.isEmpty() || TELLER.matcher(who).find()) ? "narrator" : who.isEmpty() ? "someone" : who;
  }

  static String namesRequest(JSONArray lines, String comic) {
    StringBuilder s = new StringBuilder("Comic: ").append(comic.isEmpty() ? "unknown" : comic).append("\nLines:");
    for (int i = 0; i < lines.length(); i++) {
      JSONObject l = lines.optJSONObject(i);
      if (spoken(l)) s.append('\n').append(i + 1).append(". ").append(says(l)).append(": \"").append(clean(l.optString("text"), 600)).append('"');
    }
    return s.toString();
  }

  private static JSONObject named(JSONObject x, String name) throws JSONException {
    JSONObject o = new JSONObject();
    String who = clean(x.opt("who"), 90), kind = x.optString("kind"), wiki = clean(x.opt("wiki"), 120);
    o.put("name", name).put("who", who.isEmpty() ? name : who).put("kind", KINDS.contains(kind) ? kind : "other");
    if (!wiki.isEmpty()) o.put("wiki", wiki);
    if (x.optBoolean("secret")) o.put("secret", true);
    return o;
  }

  /**
   * The names, checked: each one must really be in its line. Gives {v, lines: [[name…], …], speakers: {folded name: name}}, where a name is
   * {name, who, kind, wiki?, secret?}.
   */
  static JSONObject names(String reply, JSONArray lines) throws Exception {
    JSONObject data = null;
    // Sometimes it thinks again and writes the list a second time: the last one counts.
    Matcher m = Pattern.compile("\\{\\s*\"(?:names|speakers)\"\\s*:").matcher(reply);
    List<Integer> all = new ArrayList<>();
    while (m.find()) all.add(m.start());
    for (int i = all.size() - 1; i >= 0 && data == null; i--)
      for (int end = reply.length(), tries = 0; tries < 6 && data == null; tries++) {
        end = reply.lastIndexOf('}', end - 1);
        if (end <= all.get(i)) break;
        try {
          JSONObject o = new JSONObject(reply.substring(all.get(i), end + 1));
          if (o.optJSONArray("names") != null || o.optJSONArray("speakers") != null) data = o;
        } catch (JSONException notYet) {
          // A word after it, maybe.
        }
      }
    if (data == null) throw new java.io.IOException("format");
    List<JSONArray> per = new ArrayList<>();
    for (int i = 0; i < lines.length(); i++) per.add(new JSONArray());
    JSONArray said = list(data, "names");
    next:
    for (int i = 0; i < Math.min(300, said.length()); i++) {
      JSONObject x = said.optJSONObject(i);
      if (x == null) continue;
      int at = x.optInt("line") - 1;
      String name = clean(x.opt("name"), 60), folded = Wiki.fold(name);
      if (at < 0 || at >= per.size() || folded.isEmpty() || !spoken(lines.optJSONObject(at)) || per.get(at).length() >= 6) continue;
      String line = Wiki.fold(lines.optJSONObject(at).optString("text"));
      if (!(" " + line + " ").contains(" " + folded + " ") && !line.replace(" ", "").contains(folded.replace(" ", ""))) continue;
      for (int j = 0; j < per.get(at).length(); j++) if (Wiki.fold(per.get(at).getJSONObject(j).getString("name")).equals(folded)) continue next;
      per.get(at).put(named(x, name));
    }
    JSONObject speakers = new JSONObject();
    JSONArray who = list(data, "speakers");
    for (int i = 0; i < Math.min(60, who.length()); i++) {
      JSONObject x = who.optJSONObject(i);
      String name = x == null ? "" : clean(x.opt("name"), 80), folded = Wiki.fold(name);
      boolean here = false;
      for (int j = 0; j < lines.length() && !here; j++) here = spoken(lines.optJSONObject(j)) && Wiki.fold(lines.optJSONObject(j).optString("speaker")).equals(folded);
      if (folded.isEmpty() || !here || TELLER.matcher(name).find() || name.equalsIgnoreCase("someone") || name.equalsIgnoreCase("unknown")) continue;
      speakers.put(folded, named(x, name));
    }
    JSONArray by = new JSONArray();
    for (JSONArray l : per) by.put(l);
    return new JSONObject().put("v", VERSION).put("lines", by).put("speakers", speakers);
  }

  /** The names of the balloon under the finger: the ones in it, and then who speaks. */
  static List<JSONObject> in(JSONObject names, JSONArray lines, List<Integer> touched) throws JSONException {
    List<JSONObject> out = new ArrayList<>();
    for (int i : touched) {
      JSONArray l = list(names, "lines").optJSONArray(i);
      for (int j = 0; l != null && j < l.length(); j++) add(out, l.getJSONObject(j), false);
    }
    for (int i : touched) {
      JSONObject s = speaker(names, lines.optJSONObject(i));
      if (s != null) add(out, s, true);
    }
    return out.subList(0, Math.min(8, out.size()));
  }

  private static void add(List<JSONObject> out, JSONObject x, boolean speaking) throws JSONException {
    JSONObject mine = null;
    for (JSONObject o : out) if (mine == null && (Wiki.fold(o.getString("who")).equals(Wiki.fold(x.getString("who"))) || Wiki.fold(o.getString("name")).equals(Wiki.fold(x.getString("name"))))) mine = o;
    if (mine == null) out.add(mine = new JSONObject(x.toString()));
    if (speaking) mine.put("speaking", true);
  }

  private static JSONObject speaker(JSONObject names, JSONObject line) {
    JSONObject all = names == null ? null : names.optJSONObject("speakers");
    return all == null || line == null ? null : all.optJSONObject(Wiki.fold(line.optString("speaker")));
  }

  /** Everyone and everything named on the page: first of the balloon, who speaks and then who is mentioned. */
  static List<JSONObject> on(JSONObject names, JSONArray lines, List<Integer> touched) throws JSONException {
    List<JSONObject> out = new ArrayList<>();
    List<Integer> all = new ArrayList<>();
    for (int i = 0; i < lines.length(); i++) all.add(i);
    for (List<Integer> some : Arrays.asList(touched, all)) {
      for (int i : some) once(out, speaker(names, lines.optJSONObject(i)));
      for (int i : some) {
        JSONArray l = list(names, "lines").optJSONArray(i);
        for (int j = 0; l != null && j < l.length(); j++) once(out, l.optJSONObject(j));
      }
    }
    return out;
  }

  private static void once(List<JSONObject> out, JSONObject x) throws JSONException {
    if (x == null) return;
    for (JSONObject o : out) if (Wiki.fold(o.getString("who")).equals(Wiki.fold(x.getString("who")))) return;
    out.add(x);
  }

  // ---- What the assistant is told ------------------------------------------------------------------------------

  /** Where he is. Filled in by who asks. */
  static final class Place {
    /** "Uncanny X-Men 221 (1987) — series Uncanny X-Men, no. 221, 1987, Marvel". */
    String comic = "", folder = "";
    String series = "", year = "";
    int page, pages;
    /** Which issue of a big volume he is in, and from which page to which. */
    String part = "";
    int partFrom, partTo;
    /** The collection he reads it through, its place there, and what came before it. */
    String through = "";
    int place, of;
    List<String> before = new ArrayList<>();
    /** What was said on the pages just before this one: the page, and its lines. */
    final TreeMap<Integer, JSONArray> earlier = new TreeMap<>();
    JSONArray lines = new JSONArray();
    List<Integer> touched = new ArrayList<>();
    List<JSONObject> people = new ArrayList<>();
  }

  private static final String QUIET = "No spoilers, the most important rule:\n"
      + "- The story they are reading is the one in this issue (in a volume, the part they are in). What came out before it, even in the same saga, they may already know.\n"
      + "- Do not tell the role it plays in the story being read, nor anything that happens in it: they find that out by reading. The card stops where that story begins, and does not speak of this issue.\n"
      + "- Do not tell anything that comes after it: deaths, returns, betrayals, weddings, changes of side, revealed identities.\n"
      + "- If something about it is only revealed in this story or after it (who someone really is, what they hide, who is behind something), do not tell it, and do not let it show that there is a secret.\n"
      + "- What was known of it until then, tell as a fact. Never \"seemed\", \"was believed to be\", \"supposedly\", \"everyone thought\" or \"until then\", in any language: these words make the reader suspicious of what is coming.\n";
  private static final String FOR = "of a name that a reader met in a balloon of the comic they are reading, in the CloudPanels app. They held a finger on the balloon because they do not know, or do not remember, who or what it is, and they are stopped in the middle of the reading waiting for the answer. It may be any comic in the world: American, manga, Franco-Belgian, Brazilian.\n\n";
  private static final String START = "- name: the name it is best known by up to here, with the real name or the code name in brackets. Never a name or an identity that only comes out in this story or after it.\n"
      + "- role: in a few words, what it is and where from, such as \"X-Men villain\" or \"Batman's city\".\n"
      + "- who: a summary of who it is: what it does, its powers or skills and which side it is on. 2 to 4 short sentences.\n"
      + "- origin: its origin story: where it came from and how it became who it is. 1 to 3 short sentences.\n"
      + "Only what happens inside the story: nothing from behind the scenes (who created it, in which magazine it first came out, why the author made it so, who inspired it, what readers thought).\n";
  private static final String PAST = "- sofar: what happened to it in EARLIER stories and made it matter in the story being read. First understand the balloon they touched, and tell what explains why it is spoken of, and in that way. Only the stories that lead to this one, from the oldest to the newest, up to the last one before this issue; name those you know for sure, with the year, as in \"in Mutant Massacre (1986)\". End with its situation right before this issue, as a fact: on which side, where, alive, dead or missing. 2 to 5 short sentences.\n"
      + "- relations: what it already lived through, in earlier stories, with who speaks in the balloon and with the other characters on this page: up to 3, who speaks first. with = the name of that person; text = one short sentence. If they never met before, leave that person out.\n"
      + "Before writing, decide in before: did it already appear in stories earlier than this issue? If not, sofar and relations stay empty, without explaining it.\n";
  private static final String WHICH = "- First find out who it is. The same name may belong to different characters in different universes, times and versions: use the magazine, the year, who speaks and the other lines. The right version is the one of this magazine's universe (the main line, Ultimate, Absolute, an Elseworlds…).\n";
  private static final String SURE = "- Magazine, number and year of each event: only as they are in the Wikipedia passages, or when it is a landmark any fan knows by heart. When the passage tells the fact without saying in which magazine or year it was, tell it the same way, without magazine, number or year. A wrong number or year is worse than none.\n"
      + "- You decide, with conviction. Never make up names, numbers, years or family ties: what you do not know for sure stays out, instead of showing with a doubt. Never write in the card that something was left out, nor why.\n";

  private static String how(String code) {
    return "How to write:\n- Every field in " + T.called(code) + ", with short sentences and simple words, like a friend who knows a lot about comics. No markdown, no links, and nothing about the sources.\n- Characters by the names that readers of that language know; titles of magazines in the original.";
  }

  /** Who it is and where it comes from, written from its article. */
  static String startPrompt(String code) {
    return "You write the beginning of the short card " + FOR
        + "What to send (call show_who only once, with everything; write nothing else):\n" + START
        + "(What happened to it in earlier stories goes in another part of the card, which is not yours.)\n\n" + QUIET
        + "\nAccuracy:\n" + WHICH
        + "- Write from the Wikipedia article that comes along, checking every detail in it (a side, a number or a name changed ruins the card). What is not in the article only goes in if you are absolutely sure. It tells the whole life of the character, also what comes after the story being read: stop before it.\n" + SURE
        + "- A team, a place, an object or a saga: the same card, adapted (origin = how it came to be).\n\n" + how(code);
  }

  /** How it got to the comic being read. */
  static String pastPrompt(String code) {
    return "You write one part of the short card " + FOR
        + "Your part is: how it got to the story being read. (Who it is and its origin go in another part of the card: do not repeat them.)\n\n"
        + "What to send (call show_past only once, with everything; write nothing else):\n" + PAST + "\n" + QUIET
        + "\nAccuracy:\n" + WHICH
        + "- Think well before writing. What is the balloon saying about it? Which earlier stories explain that, and which was the last one before this issue? Of which numbers and years are you sure?\n"
        + "- Put together what you know of comics with the Wikipedia passages that come along. They also tell what comes after the story being read: stop before it. If neither they nor what you know for sure explain what the balloon says of it, search once with web_search before calling show_past.\n" + SURE
        + "- Do not repeat or explain what is written on the page: they already read that.\n"
        + "- A team, a place, an object or a saga: the same, adapted (sofar = what already happened there, with that or in that saga; relations = the tie of who speaks with it).\n\n" + how(code);
  }

  /** All of it at once, for a name that Wikipedia has nothing about: looked up on the web first. */
  static String cardPrompt(String code) {
    return "You write the short card " + FOR
        + "The card (call show_card only once, with everything; write nothing else):\n" + START + PAST + "\n" + QUIET
        + "\nAccuracy:\n" + WHICH
        + "- Search once with web_search before calling show_card, and write from what it shows.\n" + SURE
        + "- If it first appears in this story or only exists in it, say so firmly in who and leave origin, sofar and relations empty. Do not repeat what is written on the page: they already read that.\n"
        + "- A team, a place, an object or a saga: the same card, adapted (origin = how it came to be; sofar = what already happened there, with that or in that saga; relations = the tie of who speaks with it).\n\n" + how(code);
  }

  static String morePrompt(String code) {
    return "You complete the card " + FOR + "Now with the stories it appears in.\n\n"
        + "What to send (call show_more only once, with everything; write nothing else):\n"
        + "- before: the story right before the one being read in which it had an important part: the most recent one that helps to understand why it matters now (if the card they already read ends in a story, it is that one). note = one short sentence with what happened to it there.\n"
        + "- stories: 3 to 6 other important stories it appears in, from the oldest to the newest, without repeating the one in before, the first appearance or the one being read. when = before (published before the one being read) or after (published later). For the earlier ones, note with one short sentence. For the later ones, no note; leave out those whose title, or the simple fact that it is in them, already tells what happens.\n"
        + "- first: its first appearance. date = cover month and year; note = only if there was a brief appearance (cameo) before it, saying which.\n"
        + "- sources: up to 3 pages of the search that confirmed the facts (title and address).\n\n"
        + "In each story:\n"
        + "- title: as in the original, with the magazine and the numbers, such as \"Uncanny X-Men #210–213: Mutant Massacre\".\n"
        + "- series: only the name of the magazine or miniseries, as on the cover: \"Uncanny X-Men\".\n"
        + "- number: the first number of the story in that magazine: \"210\". Empty if it has none.\n"
        + "- volume: only for manga and European albums, the volume it is in: \"45\" (and number empty).\n"
        + "- year: the year it came out.\n"
        + "- arc: the name of the saga or of the collected edition that has it, if any: \"Mutant Massacre\".\n"
        + "(With this, the app finds the story in their library.)\n\n" + QUIET
        + "\nAccuracy:\n"
        + "- Write from the Wikipedia article that comes along (it also tells what comes after the story being read: careful) and confirm with web_search the first appearance and the magazines, numbers and years that the article does not say. One search is usually enough; do another only if something important is missing.\n"
        + "- You decide, with conviction. Never make anything up: what can not be confirmed stays out.\n\n"
        + "How to write: in " + T.called(code) + ", with short sentences and simple words. No markdown.";
  }

  private static String said(JSONArray lines, List<Integer> marked) {
    StringBuilder s = new StringBuilder();
    for (int i = 0, n = 0; i < lines.length() && n < 60; i++) {
      JSONObject l = lines.optJSONObject(i);
      if (!spoken(l)) continue;
      n++;
      s.append('\n').append(marked.contains(i) ? "► " : "  ").append(says(l)).append(": \"").append(clean(l.optString("text"), 400)).append('"');
    }
    return s.toString();
  }

  private static String kind(String k) {
    return k.equals("team") ? "team or organisation" : k.equals("event") ? "saga or event" : k.equals("other") ? "something else" : k;
  }

  static String request(JSONObject name, Place p) {
    StringBuilder s = new StringBuilder("Comic being read: ").append(p.comic);
    if (!p.folder.isEmpty()) s.append(" — folder: ").append(clean(p.folder, 200));
    if (p.page > 0) s.append("\nPage ").append(p.page).append(p.pages > 0 ? " of " + p.pages : "").append('.');
    if (!p.part.isEmpty()) s.append("\nInside this volume, they are in: ").append(clean(p.part, 80)).append(" (the story being read is this one).");
    if (!p.through.isEmpty()) {
      s.append("\nThey are reading it through the collection \"").append(clean(p.through, 120)).append('"');
      if (p.place > 0) s.append(" (number ").append(p.place).append(" of ").append(p.of).append(')');
      if (!p.before.isEmpty()) {
        s.append("; before this one came: ");
        for (int i = 0; i < p.before.size(); i++) s.append(i == 0 ? "" : "; ").append(clean(p.before.get(i), 100));
      }
      s.append('.');
    }
    for (Map.Entry<Integer, JSONArray> e : p.earlier.entrySet()) {
      String t = said(e.getValue(), Collections.<Integer>emptyList());
      if (!t.isEmpty()) s.append("\n\nWhat was said on page ").append(e.getKey()).append(':').append(t);
    }
    String t = said(p.lines, p.touched), is = name.optString("name"), who = name.optString("who");
    if (!t.isEmpty()) s.append("\n\nWhat is said on this page (► = the balloon they touched):").append(t);
    s.append("\n\nThe name they want to know: \"").append(clean(is, 80)).append('"');
    if (!who.isEmpty() && !Wiki.fold(who).equals(Wiki.fold(is))) s.append(" — it should be ").append(clean(who, 90));
    s.append(" (").append(kind(name.optString("kind", "other"))).append(name.optBoolean("speaking") ? "; it is who speaks in the balloon" : "").append(").");
    if (name.optBoolean("secret")) s.append("\nCareful: who this really is is a secret that only this story, or one after it, reveals. Write as if there were only what was already known of them under this name: nothing of the other name, of the life before, nor of a tie with someone that would give the secret away or hint at it. What they already did under this name in earlier issues, tell normally. The first appearance and the stories are also only the ones under this name.");
    return s.toString();
  }

  private static String quoted(String heading, String text, int max) {
    return text.isEmpty() ? "" : "\n\n" + heading + "\n<article>\n" + (text.length() > max ? text.substring(0, max) : text) + "\n</article>";
  }

  private static String people(Wiki.About w) {
    StringBuilder s = new StringBuilder();
    if (w != null) for (String[] p : w.people) s.append(quoted("What the Wikipedia article about " + clean(p[0], 90) + " says of it:", p[1], 6000));
    return s.toString();
  }

  static String startRequest(JSONObject name, Place p, Wiki.About w, String code) {
    return request(name, p) + quoted("Wikipedia article about it (only passages):", w.start, 24000) + "\n\nWrite the beginning of its card, in " + T.called(code) + ".";
  }

  static String pastRequest(JSONObject name, Place p, Wiki.About w, String code) {
    return request(name, p) + quoted("Passages of the Wikipedia article about it:", w.past, 24000) + people(w) + "\n\nWrite how it got to this story, in " + T.called(code) + ".";
  }

  static String cardRequest(JSONObject name, Place p, Wiki.About w, String code) {
    return request(name, p) + people(w) + "\n\nWrite its card, in " + T.called(code) + ".";
  }

  static String moreRequest(JSONObject name, Place p, Wiki.About w, JSONObject card, String code) {
    String role = card.optString("role"), far = card.optString("sofar");
    return request(name, p) + "\n\nThe card they already read: " + card.optString("name") + (role.isEmpty() ? "" : " — " + role) + ". " + card.optString("who") + (far.isEmpty() ? "" : "\nThe story so far: " + far)
        + quoted("Wikipedia article about it (only passages):", w == null ? "" : w.start, 24000) + "\n\nSend its other stories, in " + T.called(code) + ".";
  }

  // ---- The forms it fills in ----------------------------------------------------------------------------------------

  private static JSONObject field(String type, String about) throws JSONException {
    return new JSONObject().put("type", type).put("description", about);
  }

  private static JSONObject form(String name, JSONObject fields, String... needed) throws JSONException {
    return new JSONObject().put("name", name).put("description", "Shows it to the reader. Call it only once, with everything.").put("input_schema", new JSONObject().put("type", "object").put("properties", fields).put("required", new JSONArray(Arrays.asList(needed))));
  }

  private static void start(JSONObject f) throws JSONException {
    f.put("name", field("string", "The best known name (real name or code name in brackets).")).put("role", field("string", "What it is and where from, in a few words."))
        .put("who", field("string", "Summary of who it is. Up to 420 characters.")).put("origin", field("string", "The origin story. Up to 360 characters. Empty if it first appears in this story."));
  }

  private static void past(JSONObject f) throws JSONException {
    JSONObject one = new JSONObject().put("type", "object").put("properties", new JSONObject().put("with", field("string", "Who.")).put("text", field("string", "One short sentence."))).put("required", new JSONArray().put("with").put("text"));
    f.put("before", field("boolean", "true if it already appeared in stories earlier than this issue (even of the same saga); false if it first appears now."))
        .put("sofar", field("string", "What happened in earlier stories and made it matter in this one, with the name of each. Up to 620 characters. Nothing of this story nor of what comes after."))
        .put("relations", field("array", "What it already lived through with who is on this page, in earlier stories (up to 3).").put("items", one));
  }

  static JSONObject startForm() throws JSONException {
    JSONObject f = new JSONObject();
    start(f);
    return form("show_who", f, "name", "who");
  }

  static JSONObject pastForm() throws JSONException {
    JSONObject f = new JSONObject();
    past(f);
    return form("show_past", f, "before", "sofar", "relations");
  }

  static JSONObject cardForm() throws JSONException {
    JSONObject f = new JSONObject();
    start(f);
    past(f);
    return form("show_card", f, "name", "who", "before");
  }

  private static JSONObject story() throws JSONException {
    return new JSONObject().put("title", field("string", "The story, with the magazine and the numbers, as in the original.")).put("series", field("string", "Only the name of the magazine."))
        .put("number", field("string", "Its first number in that magazine.")).put("volume", field("string", "Only for manga and European albums: the volume it is in."))
        .put("year", field("string", "The year.")).put("arc", field("string", "The name of the saga or of the collected edition."));
  }

  static JSONObject moreForm() throws JSONException {
    JSONObject f = new JSONObject();
    f.put("before", field("object", "The most recent important story before the one being read.").put("properties", story().put("note", field("string", "One short sentence."))).put("required", new JSONArray().put("title")));
    f.put("stories", field("array", "Other important stories, in order.").put("items", new JSONObject().put("type", "object").put("properties", story().put("when", field("string", "Before or after the one being read.").put("enum", new JSONArray().put("before").put("after"))).put("note", field("string", "One short sentence; only for the earlier ones."))).put("required", new JSONArray().put("title").put("when"))));
    f.put("first", field("object", "The first appearance.").put("properties", story().put("date", field("string", "Cover month and year.")).put("note", field("string", "Only for a brief appearance before it."))).put("required", new JSONArray().put("title")));
    f.put("sources", field("array", "Pages that confirmed the facts.").put("items", new JSONObject().put("type", "object").put("properties", new JSONObject().put("title", field("string", "Title.")).put("url", field("string", "Address."))).put("required", new JSONArray().put("url"))));
    return form("show_more", f, "stories");
  }

  // ---- What comes back ------------------------------------------------------------------------------------------------

  private static final Pattern NUMBER = Pattern.compile("\\s*#\\s?(\\d{1,4})((?:\\s*(?:[–-]|e|a|and|y)\\s*#?\\d{1,4})*)(?!\\d)");

  /** The number of an issue only shows when what was read has it: sometimes it completes one it is not sure of. The rest of the sentence stays. */
  static String sure(String text, String sources) {
    if (sources.isEmpty()) return text;
    Matcher m = NUMBER.matcher(text);
    StringBuffer out = new StringBuffer();
    while (m.find()) {
      int n = Integer.parseInt(m.group(1));
      boolean has = Pattern.compile("(?:#|\\b(?:issues?|nos?\\.?|numbers?|vol(?:ume)?s?\\.?|chapters?|ch\\.?|and|to|[-–&,])\\s*#?)\\s*0*" + n + "(?!\\d)", Pattern.CASE_INSENSITIVE).matcher(sources).find();
      m.appendReplacement(out, Matcher.quoteReplacement(has ? m.group() : ""));
    }
    return m.appendTail(out).toString();
  }

  /** The first part of a card. Null: what matters is not there. */
  static JSONObject started(JSONObject in) throws JSONException {
    String name = in == null ? "" : prose(in.opt("name"), 90), who = in == null ? "" : prose(in.opt("who"), 700);
    return name.isEmpty() || who.isEmpty() ? null : new JSONObject().put("name", name).put("role", prose(in.opt("role"), 80)).put("who", who).put("origin", prose(in.opt("origin"), 600));
  }

  /** The other part. sources: what was read for it. */
  static JSONObject passed(JSONObject in, String sources) throws JSONException {
    if (in == null || in.isNull("sofar") && in.optJSONArray("relations") == null) return null;
    JSONArray all = new JSONArray();
    // Without earlier stories there is nothing to tell, whatever was written.
    if (in.has("before") && !in.optBoolean("before", true)) return new JSONObject().put("sofar", "").put("relations", all);
    JSONArray said = list(in, "relations");
    next:
    for (int i = 0; i < said.length() && all.length() < 3; i++) {
      JSONObject x = said.optJSONObject(i);
      String with = x == null ? "" : prose(x.opt("with"), 60), text = x == null ? "" : sure(prose(x.opt("text"), 320), sources);
      if (with.isEmpty() || text.isEmpty()) continue;
      for (int j = 0; j < all.length(); j++) if (Wiki.fold(all.getJSONObject(j).getString("with")).equals(Wiki.fold(with))) continue next;
      all.put(new JSONObject().put("with", with).put("text", text));
    }
    return new JSONObject().put("sofar", sure(prose(in.opt("sofar"), 1000), sources)).put("relations", all);
  }

  static String all(Wiki.About w) {
    if (w == null) return "";
    StringBuilder s = new StringBuilder(w.known).append('\n').append(w.start).append('\n').append(w.past);
    for (String[] p : w.people) s.append('\n').append(p[1]);
    return s.toString().trim();
  }

  static void into(JSONObject card, JSONObject part) throws JSONException {
    for (Iterator<String> i = part.keys(); i.hasNext(); ) {
      String key = i.next();
      card.put(key, part.get(key));
    }
  }

  private static String found(String s, String pattern) {
    Matcher m = Pattern.compile(pattern).matcher(s);
    return m.find() ? m.group() : "";
  }

  private static JSONObject story(JSONObject raw) throws JSONException {
    String title = raw == null ? "" : prose(raw.opt("title"), 160);
    if (title.isEmpty()) return null;
    JSONObject o = new JSONObject().put("title", title);
    String year = found(clean(raw.opt("year"), 12), "\\d{4}(?:\\s*[–-]\\s*\\d{2,4})?");
    if (year.isEmpty()) year = found(title, "\\b(?:19|20)\\d\\d\\b");
    String[][] more = {{"year", year}, {"series", prose(raw.opt("series"), 100)}, {"number", found(clean(raw.opt("number"), 12), "\\d+(?:\\.\\d+)?")}, {"volume", found(clean(raw.opt("volume"), 12), "\\d+")}, {"arc", prose(raw.opt("arc"), 100)}};
    for (String[] m : more) if (!m[1].isEmpty()) o.put(m[0], m[1]);
    return o;
  }

  private static JSONObject noted(JSONObject story, JSONObject raw) throws JSONException {
    String note = story == null ? "" : prose(raw.opt("note"), 260);
    return note.isEmpty() ? story : story.put("note", note);
  }

  /** The other stories, checked. secret: the pages looked at may name what the comic keeps to itself. Null: there is nothing. */
  static JSONObject more(JSONObject in, boolean secret) throws JSONException {
    if (in == null) return null;
    JSONObject before = noted(story(in.optJSONObject("before")), in.optJSONObject("before")), first = noted(story(in.optJSONObject("first")), in.optJSONObject("first"));
    if (first != null && !prose(in.optJSONObject("first").opt("date"), 40).isEmpty()) first.put("date", prose(in.optJSONObject("first").opt("date"), 40));
    JSONArray stories = new JSONArray(), sources = new JSONArray(), all = list(in, "stories"), from = list(in, "sources");
    Set<String> seen = new HashSet<>();
    if (before != null) seen.add(Wiki.fold(before.getString("title")));
    for (int i = 0; i < all.length() && stories.length() < 6; i++) {
      JSONObject raw = all.optJSONObject(i), s = story(raw);
      if (s == null || !seen.add(Wiki.fold(s.getString("title")))) continue;
      // Of what comes after the comic being read, only the title and the year, whatever was sent.
      boolean after = "after".equals(raw.optString("when"));
      s.put("when", after ? "after" : "before");
      stories.put(after ? s : noted(s, raw));
    }
    for (int i = 0; i < from.length() && sources.length() < 3 && !secret; i++) {
      String url = from.optJSONObject(i) == null ? "" : from.optJSONObject(i).optString("url").trim();
      if (!url.matches("https://[A-Za-z0-9.-]+(?:[/?#].*)?")) continue;
      boolean had = false;
      for (int j = 0; j < sources.length(); j++) had |= sources.getJSONObject(j).getString("url").equals(url);
      if (!had) sources.put(new JSONObject().put("url", url).put("title", site(url)));
    }
    if (before == null && stories.length() == 0 && first == null) return null;
    return new JSONObject().put("before", before).put("stories", stories).put("first", first).put("sources", sources);
  }

  /** Only the site: the title of a page may say too much. */
  static String site(String url) {
    String host = url.replaceFirst("^https?://", "").replaceFirst("[/?#].*$", "").replaceFirst("^www\\.", "");
    return host.equals("wikipedia.org") || host.endsWith(".wikipedia.org") ? "Wikipedia" : host;
  }

  /** "Uncanny X-Men #210–213: Mutant Massacre (1986)" */
  static String title(JSONObject story) {
    String t = story.optString("title"), y = story.optString("year");
    return y.isEmpty() || t.contains(y) ? t : t + " (" + y + ")";
  }

  /** What it lived through, first with who speaks in the balloon. */
  static List<JSONObject> relations(JSONObject card, String speaker) {
    String wanted = Wiki.fold(speaker);
    List<JSONObject> near = new ArrayList<>(), far = new ArrayList<>();
    JSONArray all = list(card, "relations");
    for (int i = 0; i < all.length(); i++) {
      JSONObject x = all.optJSONObject(i);
      String n = Wiki.fold(x.optString("with"));
      (!wanted.isEmpty() && ((" " + n + " ").contains(" " + wanted + " ") || (" " + wanted + " ").contains(" " + n + " ")) ? near : far).add(x);
    }
    near.addAll(far);
    return near;
  }
}
