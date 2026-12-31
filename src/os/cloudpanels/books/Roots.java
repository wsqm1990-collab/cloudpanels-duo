package os.cloudpanels.books;

import java.util.*;

/**
 * From a Portuguese word as it is in a sentence to the ones that a dictionary may have it as: "fechei" is under "fechar", and "corações"
 * under "coração". All of it without accents, which is how the dictionary is looked through.
 */
final class Roots {
  /** Verbs that do not follow the others: the infinitive, and then the forms that nothing else would tell. */
  private static final String[] ODD = {
    "ser sou es e somos sois sao era eras eramos ereis eram fui foste foi fomos fostes foram fora foras foramos foreis seja sejas sejamos sejais sejam fosse fosses fossemos fosseis fossem for fores formos fordes forem sendo sido sede se",
    "ir vou vais vai vamos ides vao ia ias iamos ieis iam fui foste foi fomos fostes foram fora foras foramos foreis va vas vades fosse fosses fossemos fosseis fossem for fores formos fordes forem indo ido",
    "estar estou estas esta estais estao estive estiveste esteve estivemos estivestes estiveram estivera estiveras estiveramos estivereis esteja estejas estejamos estejais estejam estivesse estivesses estivessemos estivesseis estivessem estiver estiveres estivermos estiverdes estiverem",
    "ter tenho tens tem temos tendes tinha tinhas tinhamos tinheis tinham tive tiveste teve tivemos tivestes tiveram tivera tiveras tiveramos tivereis tenha tenhas tenhamos tenhais tenham tivesse tivesses tivessemos tivesseis tivessem tiver tiveres tivermos tiverdes tiverem tende",
    "haver hei has ha havemos haveis hao houve houveste houvemos houvestes houveram houvera houveras houveramos houvereis haja hajas hajamos hajais hajam houvesse houvesses houvessemos houvesseis houvessem houver houveres houvermos houverdes houverem",
    "vir venho vens vem vimos vindes vinha vinhas vinhamos vinheis vinham vim vieste veio viemos viestes vieram viera vieras vieramos viereis venha venhas venhamos venhais venham viesse viesses viessemos viesseis viessem vier vieres viermos vierdes vierem vindo vinde",
    "ver vejo ves ve vemos vedes veem via vias viamos vieis viam vi viste viu vimos vistes viram vira viras viramos vireis veja vejas vejamos vejais vejam visse visses vissemos visseis vissem vir vires virmos virdes virem vendo visto vista vistos vistas",
    "do da dos das", "no na nos nas", "ao aos", "num numa nuns numas", "pelo pela pelos pelas", "dele dela deles delas", "nele nela neles nelas", "algum alguma alguns algumas", "nenhum nenhuma nenhuns nenhumas", "qualquer quaisquer", "qual quais", "outro outra outros outras", "mesmo mesma mesmos mesmas", "certo certa certos certas", "nu nua nus nuas", "cru crua crus cruas", "duzentos duzentas", "trezentos trezentas",
    "dar dou das da damos dais dao dei deste deu demos destes deram dera deras deramos dereis de des deis deem desse desses dessemos desseis dessem der deres dermos derdes derem dava davas davamos daveis davam dando dado dada dados dadas",
    "dizer digo dizes diz dizem disse disseste dissemos dissestes disseram dissera disseras disseramos dissereis direi diras dira diremos direis dirao diria dirias diriamos dirieis diriam diga digas digamos digais digam dissesse dissesses dissessemos dissesseis dissessem disser disseres dissermos disserdes disserem dito dita ditos ditas dize",
    "fazer faco fazes faz fazem fiz fizeste fez fizemos fizestes fizeram fizera fizeras fizeramos fizereis farei faras fara faremos fareis farao faria farias fariamos farieis fariam faca facas facamos facais facam fizesse fizesses fizessemos fizesseis fizessem fizer fizeres fizermos fizerdes fizerem feito feita feitos feitas faze",
    "trazer trago trazes traz trazem trouxe trouxeste trouxemos trouxestes trouxeram trouxera trouxeras trouxeramos trouxereis trarei traras trara traremos trareis trarao traria trarias trariamos trarieis trariam traga tragas tragamos tragais tragam trouxesse trouxesses trouxessemos trouxesseis trouxessem trouxer trouxeres trouxermos trouxerdes trouxerem",
    "poder posso podes pode podem pude pudeste pudemos pudestes puderam pudera puderas puderamos pudereis possa possas possamos possais possam pudesse pudesses pudessemos pudesseis pudessem puder puderes pudermos puderdes puderem",
    "por ponho poes poe pomos pondes poem punha punhas punhamos punheis punham pus puseste pos pusemos pusestes puseram pusera puseras puseramos pusereis porei poras pora poremos poreis porao poria porias poriamos porieis poriam ponha ponhas ponhamos ponhais ponham pusesse pusesses pusessemos pusesseis pusessem puser puseres pusermos puserdes puserem pondo posto posta postos postas puz poz puzesse puzeram puzer",
    "querer quero queres quer querem quis quiseste quisemos quisestes quiseram quisera quiseras quiseramos quisereis queira queiras queiramos queirais queiram quisesse quisesses quisessemos quisesseis quisessem quiser quiseres quisermos quiserdes quiserem quiz quizesse quizer quizeram",
    "saber sei sabes sabe sabem soube soubeste soubemos soubestes souberam soubera souberas souberamos soubereis saiba saibas saibamos saibais saibam soubesse soubesses soubessemos soubesseis soubessem souber souberes soubermos souberdes souberem",
    "caber caibo coube coubeste coubemos couberam coubera caiba caibas caibamos caibam coubesse coubessem couber couberem",
    "crer creio cres cre cremos credes creem cri creste creu creram creia creias creiamos creiais creiam cresse cressem crendo crido",
    "ler leio les le lemos ledes leem li leste leu leram leia leias leiamos leiais leiam lesse lessem lendo lido lida lidos lidas",
    "rir rio ris ri rimos rides riem riu riste riram ria rias riamos riam risse rissem rindo rido",
    "ouvir ouco oucas ouca oucamos oucais oucam oico oica", "pedir peco peca pecas pecamos pecais pecam pede pedes pedem", "medir meco meca mecas mecamos mecam", "perder perco perca percas percamos percais percam", "valer valho valha valhas valhamos valham val",
    "cobrir coberto coberta cobertos cobertas", "abrir aberto aberta abertos abertas", "escrever escrito escrita escritos escritas escripto escripta", "morrer morto morta mortos mortas", "matar morto morta mortos mortas", "acender aceso acesa acesos acesas", "prender preso presa presos presas",
    "eleger eleito eleita eleitos eleitas", "suspender suspenso suspensa suspensos suspensas", "expulsar expulso expulsa expulsos expulsas", "ganhar ganho", "gastar gasto gasta gastos gastas", "pagar pago paga pagos pagas", "entregar entregue entregues", "aceitar aceito aceite", "soltar solto solta soltos soltas",
    "imprimir impresso impressa impressos impressas", "romper roto rota rotos rotas", "frigir frito frita fritos fritas", "bom boa bons boas", "grande maior maiores", "eu me mim", "nosso nossa nossos nossas", "este esta estes estas isto", "esse essa esses essas isso", "aquele aquela aqueles aquelas aquilo", "seu sua seus suas", "meu minha meus minhas", "teu tua teus tuas",
    "um uma uns umas", "o a os as", "todo toda todos todas tudo", "avo avos", "judeu judia judeus judias", "europeu europeia", "reu re", "irmao irma irmas irmaos", "frade frei", "senhor senhora sr sra", "dois duas", "ele ela eles elas lhe lhes"
  };
  private static final Map<String, List<String>> odd = new HashMap<>();
  /** What comes before the ones that have others made from them: "conter", "propor", "desfazer". */
  private static final String[] BEFORE = {"", "re", "de", "des", "con", "com", "man", "ob", "sus", "abs", "abst", "entre", "pro", "pre", "dis", "im", "ex", "o", "su", "sobre", "trans", "inter", "contra", "contradi", "contrafa", "ante", "ad", "a", "es", "satis", "lique", "bem", "mal", "pres", "sob", "in", "per", "avi", "indis", "predis", "jus", "decom", "recom", "descom", "pressu", "expro", "transpro", "indispo", "sotto", "soto", "sobrepu"};
  private static final Set<String> MADE = new HashSet<>(Arrays.asList("ter vir ver dizer fazer trazer por querer valer crer ler rir pedir medir cobrir abrir escrever".split(" ")));

  static {
    for (String p : "de sub in pre trans circun pro re".split(" ")) for (String e : "scrito scrita scritos scritas".split(" ")) odd.put(p + e, new ArrayList<>(Arrays.asList(p + (p.equals("re") ? "e" : "") + "screver")));
    for (String l : ODD) {
      String[] w = l.split(" ");
      for (int i = 1; i < w.length; i++) {
        List<String> to = odd.get(w[i]);
        if (to == null) odd.put(w[i], to = new ArrayList<>());
        to.add(w[0]);
      }
      // What even these make as the others do: "terei", "seriam", "sermos".
      if (w[0].endsWith("r") || w[0].equals("por")) for (String e : "es mos des em ei as a emos eis ao ia ias iamos ieis iam".split(" ")) if (!odd.containsKey(w[0] + e)) odd.put(w[0] + e, new ArrayList<>(Arrays.asList(w[0])));
    }
  }

  private static final String[] AR = ("o as a amos ais am ei aste ou astes aram ava avas avamos aveis avam ara aras aramos areis arei ara aremos arao aria arias ariamos arieis ariam e es emos eis em asse asses assemos asseis assem ar ares armos ardes arem ando ado ada ados adas ai").split(" ");
  private static final String[] ER = ("o es e emos eis em i este eu estes eram ia ias iamos ieis iam era eras eramos ereis erei era eremos erao eria erias eriamos erieis eriam a as amos ais am esse esses essemos esseis essem er eres ermos erdes erem endo ido ida idos idas ei").split(" ");
  private static final String[] IR = ("o es e imos is em i iste iu istes iram ia ias iamos ieis iam ira iras iramos ireis irei iremos irao iria irias iriamos irieis iriam a as amos ais am isse isses issemos isseis issem ir ires irmos irdes irem indo ido ida idos idas ides").split(" ");

  /** What a word may be under: names of things and what is said of them; the verbs that follow the others; and the ones that do not. */
  final List<String> names = new ArrayList<>(), verbs = new ArrayList<>(), sure = new ArrayList<>();

  /** Whether it is much more likely to be that verb than anything else. */
  final boolean first;

  /** These are nearly always the verb: "era" is of "ser", much more than a time in history. */
  private static final Map<String, String> SAID = new HashMap<>();

  static {
    for (String l : new String[] {"ser \u00e9 \u00e9s s\u00e3o era eras eram foi foram fosse fossem sou somos seja sejam sido", "estar est\u00e1 est\u00e1s est\u00e3o estou", "haver h\u00e1 h\u00e1s h\u00e3o", "dar d\u00e1 d\u00e1s d\u00e3o d\u00ea deu dei", "ir v\u00e1 v\u00e1s v\u00e3o vai vou ia iam", "ler l\u00ea l\u00eas l\u00eaem leem", "ver v\u00ea v\u00eas v\u00eaem veem viu vi", "crer cr\u00ea cr\u00eaem creem", "poder p\u00f4de pode podem", "p\u00f4r p\u00f4s p\u00f5e p\u00f5em", "ter tem t\u00eam tinha tinham", "vir vem v\u00eam veio", "fazer fez faz fiz fizeram", "dizer diz disse disseram", "querer quer quis", "trazer traz trouxe", "saber sabe soube sei", "mau m\u00e1 m\u00e1s"}) {
      String[] w = l.split(" ");
      for (int i = 1; i < w.length; i++) SAID.put(w[i], Find.fold(w[0]));
    }
  }

  /** w: in small letters, as it is in the book. */
  Roots(String w) {
    Set<String> n = new LinkedHashSet<>(), v = new LinkedHashSet<>(), o = new LinkedHashSet<>();
    // "ca\u00eda", "constru\u00eddo": what is before that letter tells which verb it is.
    int split = w.indexOf('\u00ed');
    if (split > 1 && "auo".indexOf(w.charAt(split - 1)) >= 0) v.add(Find.fold(w.substring(0, split)) + (w.charAt(split - 1) == 'o' ? "er" : "ir"));
    String said = SAID.get(w);
    first = said != null;
    if (first) o.add(said);
    w = Find.fold(w);
    int cut = w.indexOf('-');
    if (cut > 1) {
      // "tir\u00e1-los", "disse-me", "dar-lhe-ei"; or two words that are one.
      String a = w.substring(0, cut), b = w.substring(cut + 1).split("-")[0];
      if (b.matches("l[oa]s?")) {
        for (String z : new String[] {a + "r", a + "s", a + "z"}) {
          v.add(z);
          odd(z, o);
          verbs(z, v);
        }
      } else if (b.matches("me|te|se|lhes?|nos|vos|[oa]s?|n[oa]s?|ei|ia|a|mos?|mas?|tos?|tas?|lhos?|lhas?")) {
        v.add(a);
        odd(a, o);
        verbs(a, v);
        if (a.endsWith("mo")) verbs(a + "s", v); // "sentamo-nos".
      }
      // "guarda-chuvas".
      if (w.endsWith("s")) n.add(w.substring(0, w.length() - 1));
    } else {
      odd(w, o);
      names(w, n);
      verbs(w, v);
    }
    names.addAll(n);
    verbs.addAll(v);
    sure.addAll(o);
  }

  private static void odd(String w, Set<String> l) {
    List<String> had = odd.get(w);
    if (had != null) l.addAll(had);
  }

  /** Of many, of women, small, and as the way in which something is done. */
  private static void names(String w, Set<String> l) {
    int n = w.length();
    if (n < 3) return;
    List<String> one = new ArrayList<>();
    if (w.endsWith("s")) {
      if (w.endsWith("oes") || w.endsWith("aes") || w.endsWith("aos")) one.add(w.substring(0, n - 3) + "ao");
      if (w.endsWith("ais") || w.endsWith("aes")) one.add(w.substring(0, n - 2) + "l");
      if (w.endsWith("eis")) {
        one.add(w.substring(0, n - 2) + "l");
        one.add(w.substring(0, n - 3) + "il");
      }
      if (w.endsWith("ois") || w.endsWith("uis")) one.add(w.substring(0, n - 2) + "l");
      if (w.endsWith("is")) one.add(w.substring(0, n - 1) + "l");
      if (w.endsWith("ns")) one.add(w.substring(0, n - 2) + "m");
      if (w.endsWith("es") && "rzsnl".indexOf(w.charAt(n - 3)) >= 0) one.add(w.substring(0, n - 2));
      one.add(w.substring(0, n - 1));
    } else one.add(w);
    for (String x : new ArrayList<>(one)) {
      int m = x.length();
      if (x.endsWith("a") && m > 3) {
        one.add(x.substring(0, m - 1) + "o");
        if (x.endsWith("ora") || x.endsWith("esa") || x.endsWith("uza") || x.endsWith("eza")) one.add(x.substring(0, m - 1));
        if (x.endsWith("eza")) one.add(x.substring(0, m - 2) + "s");
        if (x.endsWith("ona")) one.add(x.substring(0, m - 3) + "ao");
        if (x.endsWith("oa")) one.add(x.substring(0, m - 2) + "ao");
        if (x.endsWith("ola") || x.endsWith("ua")) one.add(x.substring(0, m - 1));
        one.add(x + "o"); // "crist\u00e3" is of "crist\u00e3o".
        if (x.endsWith("eia")) one.add(x.substring(0, m - 2) + "u");
        if (x.endsWith("triz")) one.add(x.substring(0, m - 4) + "dor");
      } else if (x.endsWith("a")) one.add(x + "o");
    }
    l.addAll(one);
    for (String x : one) {
      int m = x.length();
      if (x.endsWith("mente") && m > 7) {
        String a = x.substring(0, m - 5);
        l.add(a);
        if (a.endsWith("a")) l.add(a.substring(0, a.length() - 1) + "o");
      }
      if ((x.endsWith("zinho") || x.endsWith("zinha")) && m > 6) {
        String a = x.substring(0, m - 5);
        l.add(a);
        if (a.endsWith("a")) l.add(a + "o");
        l.add(a + "z");
      }
      if ((x.endsWith("inho") || x.endsWith("inha") || x.endsWith("itos") || x.endsWith("ito") || x.endsWith("ita")) && m > 5) {
        String a = x.substring(0, m - (x.endsWith("inho") || x.endsWith("inha") ? 4 : 3));
        soft(a, l, "o", "a", "e", "");
      }
      if (x.endsWith("issimo") || x.endsWith("issima")) soft(x.substring(0, m - 6), l, "o", "e", "a", "");
      if (x.endsWith("bilissimo") || x.endsWith("bilissima")) l.add(x.substring(0, m - 9) + "vel");
    }
  }

  /** "barqu-inho" is of "barco", and "amigu-inho" of "amigo". */
  private static void soft(String a, Set<String> l, String... ends) {
    for (String e : ends) {
      l.add(a + e);
      if (a.endsWith("qu")) l.add(a.substring(0, a.length() - 2) + "c" + e);
      if (a.endsWith("gu")) l.add(a.substring(0, a.length() - 2) + "g" + e);
    }
  }

  private static void verbs(String w, Set<String> l) {
    int n = w.length();
    // The ones made from the odd ones.
    for (String b : BEFORE) {
      if (b.isEmpty() || !w.startsWith(b) || n - b.length() < 2) continue;
      List<String> to = odd.get(w.substring(b.length()));
      if (to != null) for (String x : to) if (MADE.contains(x)) l.add(b + x);
    }
    if (w.endsWith("em") || w.endsWith("ens") || w.endsWith("inha") || w.endsWith("inham")) for (String b : BEFORE) if (!b.isEmpty() && w.startsWith(b)) {
      String r = w.substring(b.length());
      if (r.equals("tem") || r.equals("tens")) l.add(b + "ter");
      if (r.equals("vem") || r.equals("vens")) l.add(b + "vir");
    }
    ends(w, AR, "ar", l);
    ends(w, ER, "er", l);
    ends(w, IR, "ir", l);
    if (w.endsWith("uz")) l.add(w + "ir");
    if (w.endsWith("az") || w.endsWith("oz")) l.add(w + "er");
    if (w.endsWith("oi") || w.endsWith("ois") || w.endsWith("oem")) l.add(w.substring(0, w.lastIndexOf('o')) + "uir");
    if (w.endsWith("ui") || w.endsWith("uis")) l.add(w.substring(0, w.lastIndexOf('i')) + "ir");
    if (w.endsWith("ai") || w.endsWith("ais") || w.endsWith("aio") || w.endsWith("aia") || w.endsWith("aiam") || w.endsWith("aias")) l.add(w.substring(0, w.lastIndexOf("ai")) + "air");
    if (w.endsWith("oi") || w.endsWith("ois") || w.endsWith("oo")) l.add(w.substring(0, w.lastIndexOf('o', w.endsWith("oo") ? n - 2 : n)) + "oer");
  }

  private static void ends(String w, String[] all, String to, Set<String> l) {
    // The longest ending is the most likely to be the right one.
    List<String> found = new ArrayList<>();
    for (String e : all) if (w.length() - e.length() >= 2 && w.endsWith(e) && !found.contains(e)) found.add(e);
    Collections.sort(found, (a, b) -> b.length() - a.length());
    for (String e : found) {
      String s = w.substring(0, w.length() - e.length());
      char f = e.charAt(0);
      l.add(s + to);
      if (to.equals("ar") && f == 'e') {
        if (s.endsWith("qu")) l.add(s.substring(0, s.length() - 2) + "car");
        if (s.endsWith("gu")) l.add(s.substring(0, s.length() - 2) + "gar");
      }
      if (to.equals("ar") && s.endsWith("ei")) {
        l.add(s.substring(0, s.length() - 1) + "ar"); // "passeio".
        l.add(s.substring(0, s.length() - 2) + "iar"); // "odeio".
      }
      if (!to.equals("ar") && (f == 'a' || f == 'o')) {
        if (s.endsWith("j")) l.add(s.substring(0, s.length() - 1) + "g" + to);
        if (s.endsWith("g")) l.add(s + "u" + to); // "sigo", "ergo".
        if (s.endsWith("c")) l.add(s + to);
      }
      if (to.equals("ir")) turned(s, l);
    }
  }

  /** "sinto" is of "sentir", "durmo" of "dormir", "sobe" of "subir", "sigo" of "seguir". */
  private static void turned(String s, Set<String> l) {
    int v = s.length() - 1;
    while (v >= 0 && "aeiou".indexOf(s.charAt(v)) < 0) v--;
    if (v > 0 && s.charAt(v) == 'u' && (s.charAt(v - 1) == 'g' || s.charAt(v - 1) == 'q') && v == s.length() - 1) {
      v -= 2;
      while (v >= 0 && "aeiou".indexOf(s.charAt(v)) < 0) v--;
    }
    if (v < 0) return;
    char c = s.charAt(v), o = c == 'i' ? 'e' : c == 'e' ? 'i' : c == 'u' ? 'o' : c == 'o' ? 'u' : 0;
    if (o == 0) return;
    String t = s.substring(0, v) + o + s.substring(v + 1);
    l.add(t + "ir");
    if (t.endsWith("g")) l.add(t + "uir");
    if (t.endsWith("j")) l.add(t.substring(0, t.length() - 1) + "gir");
  }
}
