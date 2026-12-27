package os.cloudpanels.studio;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.*;
import android.graphics.*;
import android.media.MediaScannerConnection;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.duo.lite.R;
import os.cloudpanels.reader.Health;
import os.cloudpanels.reader.Meter;
import os.cloudpanels.reader.Shelves;
import os.cloudpanels.reader.Together;
import os.cloudpanels.reader.Updater;

public class Studio extends Skin {
  static final int HOME = 0, GALLERY = 1, EDIT = 2, TOUR = 3;
  int page, offset, epoch;
  SharedPreferences reading;
  Together together;
  TextView charge, tip;
  Hero readTile,drawTile;
  Tour tour;
  boolean active;
  private final BroadcastReceiver meter = new BroadcastReceiver(){
    public void onReceive(Context c,Intent i){
       if(charge==null)return;
       int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1), scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100);
       if(level<0||scale<=0)return;
       int percent=Math.min(100,Math.round(100f*level/scale));
       charge.setText(percent+"%");
       charge.setTextColor(percent<15?PEACH:LIME);
    }
  };
  /** With the tablet just turned on, this screen is here before the Wi-Fi. */
  private final BroadcastReceiver arrivals=new BroadcastReceiver(){
    public void onReceive(Context c,Intent i){
      if(!active||Health.calm()||!Updater.online(c))return;
      together.visit();
      if(page!=TOUR)look4news();
    }
  };
  private void watchBattery(){
     if(!active||charge==null)return;
     Intent state=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
     if(state!=null)meter.onReceive(this,state);
  }
  protected void onResume(){
    super.onResume();
    active=true;
    registerReceiver(arrivals,new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
    together.onChange=this::refreshTiles;
    if(!Health.calm()){
       together.visit();
       Shelves.of(this).warm();
    }
    if(page==HOME){
       refreshTiles();
       watchBattery();
    }
    if(page!=TOUR&&!Health.calm())look4news();
  }
  /** What was read may have changed, here or on the iPad. */
  void refreshTiles(){
    if(page!=HOME)return;
    if(readTile!=null)readTile.refreshLabel();
    if(drawTile!=null)drawTile.refreshLabel();
    if(tip!=null)tip.setText(tipText());
  }
  /** Once a day, whether there is a newer Duo Lite. */
  private static Updater.Found fresh;
  private static boolean looking;
  private void look4news(){
    long day=System.currentTimeMillis()/86400000L;
    if(looking||!Updater.possible()||pref.getLong("looked",0)==day)return;
    looking=true;
    Updater.check(this,(found,bad)->{
      looking=false;
      if(bad!=null)return;
      pref.edit().putLong("looked",day).apply();
      fresh=found;
      refreshTiles();
    });
  }
  void renew(){
    Pop p=new Pop("Atualizar o Duo Lite");
    TextView say=p.note("Procurando…");
    p.show();
    Updater.check(this,(found,bad)->{
      if(!p.dlg.isShowing())return;
      if(bad==null)fresh=found;
      if(found==null){say.setText(bad!=null?bad:"Você já está na versão mais nova.");return;}
      say.setText("Há uma versão nova: "+found.name+" ("+found.build+"), com "+Math.max(1,found.size/Sheet.M)+" MB. Seus desenhos, pastas e páginas continuam como estão.");
      final TextView[] go=new TextView[1];
      gap(p.body,8);
      go[0]=add(p.body,btn("Baixar e instalar",LIME,()->{
        go[0].setEnabled(false);
        Updater.bring(this,found,new Updater.Coming(){
          public void percent(int n){go[0].setText("Baixando   ·   "+n+"%");}
          public void ready(File apk,String trouble){
            if(isFinishing())return;
            go[0].setEnabled(true);go[0].setText("Baixar e instalar");
            if(trouble!=null){say.setText(trouble);return;}
            p.close();
            try{Updater.install(Studio.this,apk);}catch(Exception e){toast("Abra o arquivo em Download/CloudPanels para instalar.");}
          }
        });
      }),W,50);
      p.note("O Android pergunta antes de instalar. Toque em Instalar.");
      p.fitWindow();
    });
  }

  String tipText(){
    if(Health.calm())return "O app fechou sozinho 2 vezes   ·   Modo calmo: toque para ver";
    if(fresh!=null)return "Versão nova do Duo Lite   ·   Atualizar";
    if(together.on())return "Junto com o iPad   ·   "+together.state();
    return width<425?"Segure uma opção para escolher outra obra":"Segure Ler para a biblioteca ou Desenhar para a galeria";
  }
  public boolean onKeyDown(int key,KeyEvent event){
     if(page==HOME&&key==KeyEvent.KEYCODE_MENU&&event.getRepeatCount()==0){
        settings();return true;
     }
     return super.onKeyDown(key,event);
  }
  File folder;
  Sheet doc;
  Board board;
  boolean saving, compact;
  Runnable pending;
  Pop busy;
  final ExecutorService io = Executors.newSingleThreadExecutor();
  TextView status, projectName, zoomText, diamText, alphaText;
  Icon undo, redo;
  Icon[] tools;
  Bar diamBar, alphaBar;
  int[] recent = {
    0xff101f37, 0xfff4603a, 0xffffb94b, 0xff1fb899, 0xff456bbe, 0xff864889, 0xffc7f75b, 0xfffbf3df
  };

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    Health.watch(this);
    reading=getSharedPreferences("independent",MODE_PRIVATE);
    together=Together.of(this);
    if(!reading.contains("vol"))reading.edit().putBoolean("vol",true).apply();
    if(!pref.contains("dedicated"))pref.edit().putBoolean("dedicated",true).apply();
    folder = new File(getFilesDir(), "desenhos");
    folder.mkdirs();
    for (int i = 0; i < recent.length; i++) recent[i] = pref.getInt("hist" + i, recent[i]);
    if (b != null && b.getString("file") != null) {
      home();
      File f = new File(folder, b.getString("file"));
      if (f.exists()) open(f);
    } else if (!pref.getBoolean("tour040", false) || "tutorial".equals(getIntent().getStringExtra("destino"))) tour();
    else home();
    Health.wake(this);
  }

  /** The tutorial: by itself the first time, and whenever it is asked for. */
  void tour() {
    clean();
    page = TOUR;
    pref.edit().putBoolean("tour040", true).apply();
    tour = new Tour(this, this::home);
    root(tour.view());
  }

  public void onConfigurationChanged(Configuration cfg) {
    super.onConfigurationChanged(cfg);
    dims();
    immersive();
    if (page == HOME) home();
    else if (page == TOUR) tour();
    else if (page == GALLERY) gallery();
    else editor();
    for (Pop p : openDialogs) if (p.dlg.isShowing()) p.fitWindow();
  }

  protected void onSaveInstanceState(Bundle b) {
    if (doc != null) b.putString("file", doc.file.getName());
    super.onSaveInstanceState(b);
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    if (busy != null) return;
    // The physical Home key can arrive while an editor or reader menu is open.
    for (Pop p : new ArrayList<>(openDialogs)) p.close();
    if ("tutorial".equals(i.getStringExtra("destino"))) {
      i.removeExtra("destino");
      if (page == EDIT) after(this::tour);
      else tour();
    } else if (page == EDIT) after(this::home);
    else if (page != HOME) home();
    else immersive();
  }

  protected void onPause() {
    if (board != null) {
      board.prefs();
      board.finish(true);
      save();
    }
    if(active)unregisterReceiver(arrivals);
    active=false;
    together.onChange=null;
    together.leave();
    super.onPause();
  }

  protected void onDestroy() {
    main.removeCallbacks(later);
    for (Pop p : new ArrayList<>(openDialogs)) p.close();
    io.shutdown();
    looks.shutdown();
    super.onDestroy();
  }

  public void onBackPressed() {
    if (busy != null) return;
    if (board != null) {
      if (compact) {
        compact = false;
        editor();
      } else leave();
    } else if (page == GALLERY) home();
    else if (page == TOUR) {
      if (!tour.back()) home();
    } else if (!isDefaultHome()) super.onBackPressed();
  }

  void reader() {
    openReader("retomar");
  }

  void openReader(String dest) {
    try {
      startActivity(
          new Intent().setClassName(this, "os.cloudpanels.reader.Home").putExtra("destino", dest));
    } catch (ActivityNotFoundException e) {
      toast("O leitor do Duo está indisponível.");
    }
  }

  ComponentName alias() {
    return new ComponentName(this, getPackageName() + ".Inicio");
  }

  boolean homeEnabled() {
    return getPackageManager().getComponentEnabledSetting(alias())
        == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
  }

  boolean isDefaultHome() {
    if (!homeEnabled()) return false;
    ResolveInfo active =
        getPackageManager()
            .resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY);
    return active != null
        && active.activityInfo != null
        && getPackageName().equals(active.activityInfo.packageName);
  }

  void setHome(boolean yes) {
    try {
      int state =
          yes
              ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
              : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
      getPackageManager().setComponentEnabledSetting(alias(), state, PackageManager.DONT_KILL_APP);
      startActivity(
          new Intent(Intent.ACTION_MAIN)
              .addCategory(Intent.CATEGORY_HOME)
              .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    } catch (Exception e) {
      toast("Pressione o botão físico de início para escolher a tela.");
    }
  }

  void setup(){
    Pop intro=new Pop("Duo como tela inicial");
    intro.note("O tablet liga e já mostra Ler e Desenhar. O botão de início também volta para cá.");
    intro.note("Na próxima tela do Android, escolha Duo Lite e Sempre. Para experimentar antes, escolha Só uma vez.");
    intro.note("Se houver bloqueio de tela, ele aparece primeiro. Para voltar ao início da Samsung, segure o logotipo CloudPanels e toque em Restaurar início do Android.");
    gap(intro.body,10);
    add(intro.body,btn("Continuar",LIME,()->{intro.close();setHome(true);}),W,50);
    intro.action("Agora não",()->{});
    intro.show();
  }

  void settings(){
    if(busy!=null)return;
    Pop p = new Pop("Ajustes do Duo");
    p.action("Ler junto com o iPad   ·   "+(together.on()?together.state():"Ligar"),this::account);
    p.action("Biblioteca do MEGA",()->openReader("mega"));
    p.action("Biblioteca no tablet",()->openReader("local"));
    boolean flip=reading.getBoolean("vol",false);
    p.action("Virar páginas com volume   ·   "+(flip?"Sim":"Não"),()->{
      reading.edit().putBoolean("vol",!flip).apply();
      toast(flip?"Volume controla o som":"Volume + volta uma página. Volume − avança.");
    });
    p.action("Ver o tutorial",this::tour);
    p.action("Guia de desenho",this::help);
    p.action("Wi-Fi",()->system(Settings.ACTION_WIFI_SETTINGS));
    if(!isDefaultHome())p.action("Usar como tela inicial",this::setup);
    if(homeEnabled())p.action("Restaurar início do Android",()->confirm(
       "Restaurar início do Android?", "Sua biblioteca e seus desenhos continuam no Duo. Você poderá abrir o aplicativo pelo ícone.",
       "Restaurar",()->setHome(false)));
    if(Updater.possible())p.action(fresh!=null?"Atualizar o Duo Lite   ·   versão nova":"Procurar versão nova do Duo Lite",this::renew);
    p.action("Manutenção",this::maintenance);
    p.show();
  }

  /** The reading shared with the iPad. */
  void account(){
    Pop p=new Pop("Ler junto com o iPad");
    if(!together.on()){
      p.note("Entre com o e-mail e a senha da sincronização do CloudPanels, os mesmos do iPad. A HQ que você parar em um aparelho abre no outro na mesma página.");
      EditText mail=p.input(together.email(),120);
      mail.setHint("E-mail");mail.setHintTextColor(DIM);
      mail.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
      gap(p.body,8);
      EditText pass=p.input("",120);
      pass.setHint("Senha");pass.setHintTextColor(DIM);
      pass.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
      pass.setTypeface(normal);pass.setSaveEnabled(false);
      TextView say=p.note("");say.setTextColor(PEACH);
      final TextView[] go=new TextView[1];
      Runnable enter=()->{
        if(mail.getText().toString().trim().isEmpty()||pass.getText().length()==0){say.setText("Preencha o e-mail e a senha.");return;}
        go[0].setEnabled(false);go[0].setText("Entrando…");say.setText("");
        together.signIn(mail.getText().toString(),pass.getText().toString(),bad->{
          if(isFinishing()||!p.dlg.isShowing())return;
          go[0].setEnabled(true);go[0].setText("Entrar");
          if(bad!=null){say.setText(bad);p.fitWindow();return;}
          pass.setText("");p.close();
          if(tour!=null&&page==TOUR)tour.go(4);
          share();
        });
      };
      pass.setOnEditorActionListener((t,i,e)->{enter.run();return true;});
      go[0]=add(p.body,btn("Entrar",LIME,enter),W,50);
      p.note("A senha não fica guardada no tablet. O CloudPanels do iPad não é alterado.");
      p.dlg.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
      p.show();
      return;
    }
    p.note(together.email()+"\n"+together.state());
    p.action("Atualizar agora",()->{together.soon(0);toast("Atualizando…");});
    boolean gives=together.gives();
    p.action("Levar para o iPad o que eu leio aqui   ·   "+(gives?"Sim":"Não"),()->{together.gives(!gives);account();});
    p.action("Sair da conta neste tablet",()->confirm("Sair da conta?","Este tablet para de acompanhar o iPad. Nada é apagado, aqui nem lá.","Sair",
       ()->together.signOut(()->{refreshTiles();toast("Conta desligada neste tablet");})));
    p.show();
  }

  private void share(){
    Pop p=new Pop("Ler junto com o iPad");
    p.note("Pronto. As páginas em que você parou no iPad já valem aqui.");
    p.note("Quer que o que você ler aqui também apareça no iPad? Só a página de cada HQ é mandada: suas coleções e o resto ficam como estão.");
    gap(p.body,8);
    add(p.body,btn("Sim, nos dois sentidos",LIME,()->{p.close();together.gives(true);toast("Tablet e iPad na mesma página");}),W,50);
    p.action("Só trazer do iPad para cá",()->together.gives(false));
    p.show();
  }

  void system(String action){
     try{startActivity(new Intent(action));}
     catch(Exception ex){toast("Ajustes indisponíveis neste tablet.");}
  }

  void maintenance(){
    Pop p=new Pop("Manutenção");
    String version="";
    try{PackageInfo i=getPackageManager().getPackageInfo(getPackageName(),0);version=i.versionName+" ("+i.versionCode+")";}catch(Exception e){}
    p.note("Duo Lite "+version+"   ·   Android "+Build.VERSION.RELEASE+"   ·   "+Build.MODEL);
    for(String[] l:Health.lines(this)){
      LinearLayout r=add(p.body,pad(row(),4,3),W,H);
      put(r,label(l[0],14,DIM,false),0,H,1);
      gap(r,8);
      add(r,label(l[1],14,TXT,true),H,H);
    }
    TextView net=p.note("");
    net.setVisibility(View.GONE);
    gap(p.body,6);
    add(p.body,btn("Testar as conexões",BLOCK,()->{
      net.setVisibility(View.VISIBLE);net.setText("Testando…");p.fitWindow();
      Health.connections(this,(mega,conta)->{if(p.dlg.isShowing()){net.setText("MEGA: "+mega+"\nConta do iPad: "+conta);p.fitWindow();}});
    }),W,48);
    if(Health.fall(this)!=null)p.action("Ver por que fechou sozinho",this::fell);
    p.action("Limpar o que foi guardado para abrir rápido",()->io.execute(()->{Health.clean(this);main.post(()->toast("Limpo. As HQs salvas no cartão continuam."));}));
    p.action("Configurações do Android",()->system(Settings.ACTION_SETTINGS));
    p.action("Escolher tela inicial",()->system("android.settings.HOME_SETTINGS"));
    p.action("Bloqueio de tela do Android",()->system("android.app.action.SET_NEW_PASSWORD"));
    p.note("Esta tela pode ser mostrada a outra pessoa: nela não aparecem títulos, pastas nem links.");
    p.show();
  }

  /** Where in the code it stopped, to be shown to who takes care of the app. */
  void fell(){
    String what=Health.fall(this);
    if(what==null)return;
    Pop p=new Pop("Por que fechou");
    p.note("Tire uma foto desta tela com o celular e mostre a quem cuida do app. Aqui não aparecem títulos, pastas nem links.");
    TextView t=p.note(what);
    t.setTypeface(Typeface.MONOSPACE);t.setTextSize(11);t.setTextColor(TXT);
    p.action("Enviar por Bluetooth ou e-mail",()->{
      try{startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT,"Duo Lite").putExtra(Intent.EXTRA_TEXT,what),"Enviar"));}
      catch(Exception e){toast("Nenhum app para enviar. Tire uma foto da tela.");}
    });
    p.action("Procurar versão nova do Duo Lite",this::renew);
    p.action("Apagar este registro",()->{Health.forget(this);toast("Apagado");});
    p.show();
  }

  File currentArt(){
     String id=pref.getString("lastArt","");
     if(!id.endsWith(Sheet.EXT)||id.indexOf('/')>=0)return null;
     File f=new File(folder,id);
     return f.isFile()?f:null;
  }

  void rememberArt(Sheet art){
     if(art==null||art.file==null||!art.file.isFile())return;
     pref.edit().putString("lastArt",art.file.getName()).putString("lastArtName",art.title).apply();
  }

  void help() {
    Pop p = new Pop("Guia de desenho");
    p.note(
        "Desenhe com um dedo ou caneta. Para mover a tela e ajustar o zoom, use dois dedos. Um"
            + " toque rápido com dois dedos desfaz o último traço.");
    p.note(
        "Toque no lápis para trocar de pincel, na gota para colher uma cor e no círculo para"
            + " escolher outra. Em Formas, arraste de uma ponta à outra.");
    p.note(
        "As barras ajustam o tamanho em pixels e a opacidade. Em Camadas, desenhe em uma camada"
            + " vazia acima das cores. Para pintar um contorno de outra camada com o balde, use"
            + " Todas as visíveis como referência.");
    p.note(
        "A grade ajuda no esboço e não sai no PNG. O espelho inverte apenas a visualização. Toque"
            + " na porcentagem de zoom para ajustar a página.");
    p.note(
        "Os projetos ficam dentro do app. Antes de desinstalar ou trocar o sistema, exporte uma"
            + " cópia de cada projeto com as camadas. O PNG é uma imagem única.");
    p.action("Entendi", () -> {});
    p.show();
  }

  void root(View v) {
    v.setBackgroundColor(BG);
    setContentView(v);
    immersive();
  }

  void clean() {
    epoch++;
    main.removeCallbacks(later);
    if (board != null) {
      board.prefs();
      board.finish(false);
      look();
    }
    board = null;
    tour = null;
    readTile=drawTile=null;charge=tip=null;
    doc = null;
    status = null;
    compact = false;
  }

  void header(LinearLayout body, boolean isStart) {
    LinearLayout h = add(body, row(), W, land ? 64 : 76);
    if (isStart) {
      LinearLayout name=add(h,row(),H,W);
      ImageView logo = add(name, new ImageView(this), width<400?34:44, width<400?34:44);
      logo.setImageResource(R.drawable.cloud);
      gap(name, 8);
      add(name, one("CloudPanels", width < 400 ? 17 : 22, TXT, true), H, W);
      if(width>=430){
        gap(name, 9);
        bg(add(name, pad(one("DUO", 11, LIME, true), 8, 3), H, H), 0xff233b38, 5);
      }
      name.setFocusable(true);
      name.setContentDescription("CloudPanels. Mantenha pressionado para abrir os ajustes.");
      name.setOnLongClickListener(v->{settings();return true;});
      name.setOnClickListener(v->toast("Segure o logotipo para abrir os ajustes."));
      flex(h);
      if(width>=350){
        TextClock clock=add(h,new TextClock(this),H,H);
        clock.setFormat12Hour("HH:mm");clock.setFormat24Hour("HH:mm");
        clock.setTextSize(15);clock.setTextColor(TXT);clock.setTypeface(bold);
        gap(h,13);
      }
      charge=add(h,pad(one("",14,LIME,true),9,4),H,H);
      bg(charge,0xff21353c,8);
      watchBattery();
    } else {
      add(h, ic("back", "Início", this::home), 44, 46);
      put(h, one("Desenhos", width < 420 ? 20 : 24, TXT, true), 0, W, 1);
      add(h, ic("more", "Como desenhar", this::help), 48, 48);
      gap(h, 6);
      add(h, btn("+  Novo", LIME, this::newPage), H, 42);
    }
  }

  void home() {
    clean();
    page = HOME;
    offset = 0;
    LinearLayout body = pad(col(), land ? 22 : width < 400 ? 14 : 24, 0);
    header(body, true);
    LinearLayout pair = put(body, box(land), W, 0, 1);
    put(pair, readTile=new Hero(false), land ? 0 : W, land ? W : 0, 1);
    gap(pair, 14);
    put(pair,drawTile=new Hero(true), land ? 0 : W, land ? W : 0, 1);
    if(height>400){
      tip=add(body,one(tipText(),width<425?12:14,DIM,false),W,land?40:48);
      tip.setGravity(Gravity.CENTER);
      tip.setOnClickListener(v->{if(Health.calm())maintenance();else if(fresh!=null)renew();else if(together.on())account();});
    }else gap(body,10);
    root(body);
  }

  /** Pictures for the big buttons, made off the main thread and kept while the app lives. */
  final ExecutorService looks = Executors.newSingleThreadExecutor();
  private static final Map<String, Bitmap> ready = new LinkedHashMap<String, Bitmap>();

  /** The drawing as it was left, for its button. */
  void look(){
    if(doc==null||doc.file==null||(doc.saved<0&&doc.version==0))return;
    final String id=doc.file.getName();
    if(id.equals(pref.getString("lookOf",""))&&pref.getInt("lookAt",-1)==doc.version&&doc.version>0)return;
    final int version=doc.version;
    try{
      final Bitmap b=doc.flatten(900);
      looks.execute(()->{
        try{
          File tmp=new File(getFilesDir(),"capa-desenho.novo"),f=new File(getFilesDir(),"capa-desenho.jpg");
          try(FileOutputStream out=new FileOutputStream(tmp)){b.compress(Bitmap.CompressFormat.JPEG,86,out);}
          if(tmp.renameTo(f))pref.edit().putString("lookOf",id).putInt("lookAt",version).apply();
        }catch(Exception e){}
        b.recycle();
        main.post(()->{if(drawTile!=null)drawTile.picture();});
      });
    }catch(OutOfMemoryError e){}
  }

  /** Where the picture of a button comes from: what is being read or drawn, or the one of the app. */
  private File source(boolean drawing){
    if(Health.calm())return null;
    if(!drawing)return Shelves.of(this).picture();
    File f=new File(getFilesDir(),"capa-desenho.jpg"),art=currentArt();
    return art!=null&&art.getName().equals(pref.getString("lookOf",""))&&f.isFile()?f:null;
  }

  class Hero extends View {
    boolean drawing, own;
    String subtitle="";
    int n,total;
    void refreshLabel(){
       if(drawing){
         subtitle=currentArt()==null?"Meus desenhos":pref.getString("lastArtName","Último desenho");
       }else{
         n=reading.getInt("ultimaPagina",0);total=reading.getInt("ultimaTotal",0);
         subtitle=n<1||total==0?"Minha biblioteca do MEGA":reading.getString("ultimaTitulo","Última leitura");
       }
       setContentDescription((drawing?"Desenhar. ":"Ler. ")+subtitle+(!drawing&&n>0&&total!=0?". Página "+n+(total>0?" de "+total:""):"")+(drawing?". Segure para a galeria.":". Segure para a biblioteca."));
       picture();
       invalidate();
    }
    Bitmap b;
    String shown="";
    long since;
    Paint paint = new Paint(7);
    Path mask = new Path(), arrow = glyph("arrow");
    RectF frame = new RectF();
    Matrix mat = new Matrix();
    LinearGradient fade;

    Hero(boolean draw) {
      super(Studio.this);
      drawing = draw;
      refreshLabel();
      setOnLongClickListener(v->{if(drawing)gallery();else openReader("mega");return true;});
      setFocusable(true);
      setOnClickListener(
          v -> {
            if (drawing){
               File f=currentArt();
               if(f==null)gallery();else open(f);
            }else reader();
          });
    }

    void picture(){
      final File f=source(drawing);
      final String key=(drawing?"d":"l")+(f==null?"":f.getName()+f.lastModified());
      if(key.equals(shown))return;
      Bitmap hit=ready.get(key);
      if(hit!=null){set(key,hit,f!=null,false);return;}
      looks.execute(()->{
        try{
          BitmapFactory.Options o=new BitmapFactory.Options();
          o.inPreferredConfig=Bitmap.Config.RGB_565;o.inDither=true;
          Bitmap x;
          if(f!=null)x=BitmapFactory.decodeFile(f.getPath(),o);
          else try(InputStream in=getAssets().open(drawing?"capa-desenhar.jpg":"capa-ler.jpg")){x=BitmapFactory.decodeStream(in,null,o);}
          if(x==null)return;
          main.post(()->{
            while(ready.size()>3)ready.remove(ready.keySet().iterator().next());
            ready.put(key,x);
            set(key,x,f!=null,true);
          });
        }catch(Exception|OutOfMemoryError e){}
      });
    }

    private void set(String key,Bitmap x,boolean mine,boolean soft){
      shown=key;b=x;own=mine;
      since=soft?SystemClock.uptimeMillis():0;
      fit(getWidth(),getHeight());
      invalidate();
    }

    private void fit(int w,int h){
      if(b==null||w==0||h==0)return;
      float s = Math.max((float) w / b.getWidth(), (float) h / b.getHeight());
      mat.setScale(s, s);
      // A page of a comic: its upper part. The pictures of the app: their middle.
      mat.postTranslate((w - s * b.getWidth()) * (own?.5f:.8f), (h - s * b.getHeight()) * (own&&!drawing?.05f:.47f));
      // Anything may be under the letters when the picture is his: a darker foot.
      fade = own
          ? new LinearGradient(0, h, 0, 0, new int[] {0xfa071221, 0xe0091424, 0x50091424, 0x14091424}, new float[] {0, .3f, .58f, 1}, Shader.TileMode.CLAMP)
          : new LinearGradient(0, h, w * .65f, h * .22f, new int[] {0xfe071221, 0xc6091424, 0x00091424}, new float[] {0, .36f, 1}, Shader.TileMode.CLAMP);
    }

    protected void drawableStateChanged() {
      super.drawableStateChanged();
      invalidate();
    }

    protected void onSizeChanged(int w, int h, int ow, int oh) {
      frame.set(0, 0, w, h);
      mask.reset();
      mask.addRoundRect(frame, dp(22), dp(22), Path.Direction.CW);
      fade = null;
      fit(w,h);
    }

    protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight();
      c.save();
      c.clipPath(mask);
      c.drawColor(BLOCK);
      paint.setStyle(Paint.Style.FILL);
      paint.setAlpha(255);
      if (b != null) {
        long t = SystemClock.uptimeMillis() - since;
        if (t < 220) {
          paint.setAlpha((int) (255 * t / 220));
          postInvalidateDelayed(30);
        }
        c.drawBitmap(b, mat, paint);
        paint.setAlpha(255);
      }
      if (fade != null) {
        paint.setShader(fade);
        c.drawRect(frame, paint);
        paint.setShader(null);
      }
      float x = dp(width < 400 ? 20 : 27), y = h - x;
      int tone = drawing ? 0xffffb080 : LIME;
      paint.setTypeface(bold);
      paint.setTextSize(Math.min(dp(46), h * .18f));
      paint.setColor(TXT);
      c.drawText(drawing ? "Desenhar" : "Ler", x, y - dp(24), paint);
      paint.setTypeface(normal);
      paint.setTextSize(dp(width < 420 ? 14 : 16));
      paint.setColor(0xffebf1ff);
      // Below zero: the comic was closed before all its pages were counted, and this is a guess.
      String tail=drawing||n<1||total==0?"":total>0?"   ·   "+n+" / "+total:"   ·   Pág. "+n;
      float room=Math.max(dp(20),w-2*x-dp(62)-paint.measureText(tail));
      int fit=paint.breakText(subtitle,true,room,null);
      String label=fit<subtitle.length()?subtitle.substring(0,Math.max(0,paint.breakText(subtitle,true,Math.max(1,room-paint.measureText("…")),null)))+"…":subtitle;
      c.drawText(label+tail,x,y,paint);
      if(!drawing&&n>0&&total!=0&&h>dp(125)){
         float end=w-x-dp(66),dy=h-dp(11);
         paint.setColor(0x60445264);
         c.drawRect(x,dy,end,dy+dp(3),paint);
         paint.setColor(LIME);
         c.drawRect(x,dy,x+(end-x)*Math.min(1f,n/(float)Math.abs(total)),dy+dp(3),paint);
      }
      float cx = w - x - dp(22), cy = y - dp(25);
      paint.setColor(tone);
      c.drawCircle(cx, cy, dp(24), paint);
      if (isPressed()) c.drawColor(0x373e5970);
      c.translate(cx, cy);
      c.scale(dpi, dpi);
      c.translate(-12, -12);
      paint.setColor(BG);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeCap(Paint.Cap.ROUND);
      paint.setStrokeJoin(Paint.Join.ROUND);
      paint.setStrokeWidth(2.3f);
      c.drawPath(arrow, paint);
      c.restore();
    }
  }

  void gallery() {
    clean();
    page = GALLERY;
    int tag = epoch;
    LinearLayout body = pad(col(), width < 420 ? 12 : 21, 0);
    header(body, false);
    ScrollView scroll = put(body, new ScrollView(this), W, 0, 1);
    LinearLayout list = col();
    scroll.addView(list);
    File[] all = folder.listFiles((dir, n) -> n.endsWith(Sheet.EXT));
    if (all == null) all = new File[0];
    Arrays.sort(all, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
    int cols = land ? 3 : 2, count = cols * 4;
    if (offset >= all.length) offset = 0;
    if (offset == 0) {
      LinearLayout strip = pad(row(), 14, 9);
      bg(strip, BAR, 14);
      add(list, strip, W, 88);
      gap(list, 17);
      ImageView art = add(strip, new ImageView(this), 68, 68);
      looks.execute(() -> {
        try (InputStream in = getAssets().open("capa-desenhar.jpg")) {
          BitmapFactory.Options o = new BitmapFactory.Options();
          o.inSampleSize = 8;
          Bitmap small = BitmapFactory.decodeStream(in, null, o);
          main.post(() -> art.setImageBitmap(small));
        } catch (Exception ex) {
        }
      });
      gap(strip, 12);
      LinearLayout info = put(strip, col(), 0, H, 1);
      add(info, one("Brisa", 19, TXT, true), W, 26);
      add(info, label("Exemplo em camadas", 13, DIM, false), W, H);
      add(strip, btn("Testar", BLOCK, this::demo), H, 44);
      strip.setOnClickListener(v -> demo());
    }
    LinearLayout info = add(list, row(), W, 37);
    put(info, one("Galeria  ·  " + all.length, 17, TXT, true), 0, W, 1);
    add(info, btn("Importar", 0, () -> pick(false)), H, W).setTextColor(LIME);
    gap(list, 8);
    LinearLayout line = null;
    int side = Math.min(260, (width - (width < 420 ? 24 : 42) - (cols - 1) * 12) / cols);
    int total = Math.min(count, all.length - offset + 1);
    boolean empty = all.length == 0;
    if (empty) total = cols;
    for (int k = 0; k < total; k++) {
      if (k % cols == 0) {
        line = add(list, row(), W, side + 57);
        gap(list, 14);
      } else gap(line, 12);
      LinearLayout cell = put(line, col(), 0, W, 1);
      bg(cell, BAR, 14);
      if (k == 0 || empty) {
        int i = k;
        Runnable r =
            () -> {
              if (i == 0) newPage();
              else if (i == 1) blank(768, 1024, true);
              else blank(1024, 600, false);
            };
        cell.setGravity(C);
        cell.setBackground(shape(i == 0 ? 0xff182f32 : BAR, 14, i == 0 ? 0xff35593d : LINE));
        Icon plus = add(cell, ic(i == 0 ? "plus" : "layers", "Criar desenho", r), 54, 54);
        plus.tint = i == 0 ? LIME : PEACH;
        plus.side = 37;
        TextView t =
            add(
                cell,
                one(
                    i == 0 ? "Novo desenho" : i == 1 ? "Página de HQ" : "Paisagem",
                    width < 390 ? 14 : 18,
                    i == 0 ? LIME : TXT,
                    true),
                H,
                38);
        t.setGravity(C);
        if (i > 0) add(cell, one(i == 1 ? "4 quadros" : "1024 × 600", 13, DIM, false), H, 22);
        cell.setOnClickListener(v -> r.run());
        continue;
      }
      final File f = all[offset + k - 1];
      ImageView t = add(cell, new ImageView(this), W, side);
      t.setScaleType(ImageView.ScaleType.FIT_CENTER);
      t.setBackgroundColor(0xff202f44);
      LinearLayout bar = add(cell, pad(row(), 7, 0), W, 57);
      LinearLayout title = put(bar, col(), 0, H, 1);
      TextView name = add(title, one("Abrindo…", 15, TXT, true), W, 23),
          spec = add(title, one("", 12, DIM, false), W, 18);
      add(
          bar,
          ic("more", "Opções do desenho", () -> fileOptions(f, name.getText().toString())),
          42,
          48);
      cell.setOnClickListener(v -> open(f));
      cell.setOnLongClickListener(
          v -> {
            fileOptions(f, name.getText().toString());
            return true;
          });
      io.execute(
          () -> {
            try {
              Sheet.Thumb item = new Sheet.Thumb(f);
              main.post(
                  () -> {
                    if (tag == epoch && !isFinishing()) {
                      t.setImageBitmap(item.art);
                      name.setText(item.name);
                      spec.setText(item.spec);
                    }
                  });
            } catch (Exception e) {
              main.post(
                  () -> {
                    if (tag == epoch) name.setText("Erro ao abrir");
                  });
            }
          });
    }
    if (line != null)
      for (int k = total; k % cols != 0; k++) {
        gap(line, 12);
        put(line, new Space(this), 0, W, 1);
      }
    if (empty) {
      add(
          list,
          pad(
              label(
                  "Comece por Brisa para testar a caneta. O Duo guarda o original e cria uma"
                      + " cópia para você desenhar.",
                  15,
                  DIM,
                  false),
              6,
              6),
          W,
          H);
      add(list, btn("Como desenhar", BLOCK, this::help), W, 46);
    }
    if (offset > 0)
      add(
          list,
          btn(
              "Página anterior",
              BLOCK,
              () -> {
                offset = Math.max(0, offset - count + 1);
                gallery();
              }),
          W,
          46);
    if (offset + count - 1 < all.length) {
      gap(list, 8);
      add(
          list,
          btn(
              "Mais desenhos",
              BLOCK,
              () -> {
                offset += count - 1;
                gallery();
              }),
          W,
          46);
    }
    gap(list, 16);
    root(body);
  }

  void fileOptions(File f, String title) {
    Pop p = new Pop(title);
    p.action("Abrir", () -> open(f));
    p.action(
        "Criar uma cópia",
        () ->
            load(
                () -> {
                  Sheet d = Sheet.read(folder, f, true);
                  d.title = "Cópia de " + d.title.substring(0, Math.min(30, d.title.length()));
                  return d;
                }));
    p.action("Guardar projeto fora do app", () -> export(f, title));
    p.action(
            "Excluir",
            () ->
                confirm(
                    "Excluir desenho?",
                    "A cópia de “"
                        + title
                        + "” guardada neste app será removida. Essa ação não pode ser desfeita.",
                    "Excluir",
                    () -> {
                      if (!f.delete()) toast("Não foi possível excluir");
                      gallery();
                    }))
        .setTextColor(PEACH);
    p.show();
  }

  void newPage() {
    Pop p = new Pop("Novo desenho");
    p.note("Comece com o formato leve para testar o traço no tablet.");
    p.action("Retrato leve     ·     600 × 900", () -> blank(600, 900, false));
    p.action("Quadrado     ·     768 × 768", () -> blank(768, 768, false));
    p.action("Paisagem     ·     1024 × 600", () -> blank(1024, 600, false));
    p.action("Página de HQ     ·     768 × 1024", () -> blank(768, 1024, true));
    p.action(
        "Tamanho personalizado",
        () -> {
          Pop z = new Pop("Largura e altura");
          z.note("Use até 1.048.576 pixels, com 48 a 1600 por lado.");
          EditText x = z.input("600", 4);
          gap(z.body, 8);
          EditText y = z.input("900", 4);
          x.setInputType(InputType.TYPE_CLASS_NUMBER);
          y.setInputType(InputType.TYPE_CLASS_NUMBER);
          gap(z.body, 14);
          pair(
              z.body,
              "Cancelar",
              z::close,
              "Criar",
              () -> {
                try {
                  int a = Integer.parseInt(x.getText().toString()),
                      b = Integer.parseInt(y.getText().toString());
                  if (Sheet.size(a, b)) {
                    z.close();
                    blank(a, b, false);
                    return;
                  }
                } catch (Exception e) {
                }
                toast("Tamanho fora do limite");
              });
          z.show();
        });
    p.show();
  }

  void blank(int w, int h, boolean comic) {
    load(
        () -> {
          Sheet d =
              new Sheet(
                  folder,
                  w,
                  h,
                  "Desenho "
                      + new SimpleDateFormat("dd.MM · HH'h'mm", Locale.US).format(new Date()));
          d.init();
          if (comic) {
            d.title = "Minha HQ";
            Bitmap f = Sheet.blank(w, h);
            Canvas c = new Canvas(f);
            Paint p = new Paint(3);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(6);
            p.setColor(0xff112035);
            c.drawRect(26, 26, 742, 380, p);
            c.drawRect(26, 400, 374, 710, p);
            c.drawRect(394, 400, 742, 710, p);
            c.drawRect(26, 730, 742, 998, p);
            d.layers.add(new Sheet.L(f, "Quadros"));
          }
          return d;
        });
  }

  void demo() {
    load(() -> Sheet.demo(this, folder));
  }

  void open(File f) {
    load(() -> Sheet.read(folder, f, false));
  }

  interface Load {
    Sheet fetch() throws Exception;
  }

  void load(Load task) {
    if (busy != null) return;
    showBusy("Abrindo desenho…");
    io.execute(
        () -> {
          try {
            Sheet d = task.fetch();
            main.post(
                () -> {
                  hideBusy();
                  if (isFinishing() || isDestroyed()) return;
                  doc = d;
                  page = EDIT;
                  try {
                    board = new Board(this, d);
                    editor();
                    rememberArt(d);
                    if (d.version != d.saved) changed();
                  } catch (OutOfMemoryError ex) {
                    gallery();
                    toast("Pouca memória. Tente um tamanho menor.");
                  }
                });
          } catch (Exception | OutOfMemoryError e) {
            main.post(
                () -> {
                  hideBusy();
                  if (!isFinishing()) {
                    gallery();
                    toast("Não foi possível abrir o projeto. O original foi preservado.");
                  }
                });
          }
        });
  }

  void showBusy(String title) {
    if (isFinishing() || busy != null) return;
    busy = new Pop(title);
    busy.dlg.setCancelable(false);
    busy.dlg.setCanceledOnTouchOutside(false);
    busy.head.setVisibility(View.GONE);
    busy.note(title);
    busy.show();
  }

  void hideBusy() {
    if (busy != null) busy.close();
    busy = null;
  }

  void editor() {
    if (board == null) return;
    boolean narrow = width < 410;
    if (board.getParent() != null) ((ViewGroup) board.getParent()).removeView(board);
    LinearLayout out = col();
    int side = narrow ? 41 : 52;
    LinearLayout header = add(out, pad(row(), 4, 0), W, land ? 49 : 58);
    header.setBackgroundColor(BAR);
    add(header, ic("back", "Salvar e voltar", this::leave), side, W);
    LinearLayout info = put(header, col(), 0, H, 1);
    projectName = add(info, one("", narrow ? 15 : 17, TXT, true), W, 23);
    status = add(info, one("", narrow ? 11 : 13, DIM, false), W, 18);
    info.setOnClickListener(v -> rename());
    undo = add(header, ic("undo", "Desfazer", () -> step(true)), side, W);
    redo = add(header, ic("redo", "Refazer", () -> step(false)), side, W);
    add(header, ic("download", "Salvar e exportar", this::downloads), side, W).tint = LIME;
    add(header, ic("more", "Opções de desenho", this::options), side, W);
    FrameLayout frame = put(out, new FrameLayout(this), W, 0, 1);
    frame.addView(board, new FrameLayout.LayoutParams(W, W));
    LinearLayout meters = add(out, pad(row(), narrow ? 6 : 16, 0), W, land ? 46 : 53);
    meters.setBackgroundColor(BAR);
    diamText = add(meters, one("", 13, LIME, true), narrow ? 42 : 55, W);
    diamText.setGravity(C);
    diamBar =
        put(
            meters,
            new Bar(
                "Tamanho",
                1,
                104,
                5,
                (v, end) -> {
                  board.diam[board.slot()] = v;
                  diamText.setText(v + " px");
                }),
            0,
            W,
            1);
    gap(meters, narrow ? 5 : 12);
    alphaText = add(meters, one("", 13, 0xff94dafa, true), narrow ? 39 : 52, W);
    alphaText.setGravity(C);
    alphaBar =
        put(
            meters,
            new Bar(
                "Opacidade",
                1,
                100,
                100,
                (v, end) -> {
                  board.strength[board.slot()] = v;
                  alphaText.setText(v + "%");
                }),
            0,
            W,
            1);
    alphaBar.color = 0xff94dafa;
    gap(meters, narrow ? 6 : 14);
    zoomText = add(meters, btn("100%", BLOCK, board::fit), narrow ? 57 : 77, 34);
    zoomText.setPadding(0, 0, 0, 0);
    LinearLayout dock = add(out, pad(row(), narrow ? 2 : 12, 0), W, land ? 55 : 65);
    dock.setBackgroundColor(BG);
    tools =
        new Icon[] {
          ic("pen", "Pincéis", this::brushes),
          ic("eraser", "Borracha", () -> board.tool(6)),
          ic(
              "fill",
              "Balde",
              () -> {
                if (board.mode == 7) bucket();
                else {
                  board.tool(7);
                  toast("Toque no balde de novo para ajustar");
                }
              }),
          ic("drop", "Conta-gotas", () -> board.tool(8)),
          ic("shapes", "Formas", this::shapes),
          ic("color", "Cor", this::colors),
          ic("layers", "Camadas", this::layers)
        };
    for (Icon i : tools) put(dock, i, 0, W, 1);
    tools[5].side = 34;
    if (compact) {
      header.setVisibility(View.GONE);
      dock.setVisibility(View.GONE);
      meters.setVisibility(View.GONE);
      Icon open =
          ic(
              "expand",
              "Mostrar ferramentas",
              () -> {
                compact = false;
                editor();
              });
      bg(open, 0xca091422, 12);
      FrameLayout.LayoutParams lp =
          new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP | Gravity.RIGHT);
      lp.setMargins(0, dp(7), dp(7), 0);
      frame.addView(open, lp);
    }
    update();
    zoomChanged();
    root(out);
  }

  void zoomChanged() {
    if (zoomText != null && board != null) zoomText.setText(Math.round(board.zoom * 100) + "%");
  }

  void update() {
    if (board == null || status == null) return;
    int m = board.mode;
    projectName.setText(doc.title);
    status.setText(
        Board.names[m]
            + "  ·  "
            + (saving ? "Salvando…" : doc.saved == doc.version ? "Salvo" : "Editando"));
    undo.setEnabled(!doc.back.isEmpty());
    redo.setEnabled(!doc.forward.isEmpty());
    undo.invalidate();
    redo.invalidate();
    for (int i = 0; i < 5; i++) {
      tools[i].active = i == (m < 6 ? 0 : m == 6 ? 1 : m == 7 ? 2 : m == 8 ? 3 : 4);
      tools[i].invalidate();
    }
    tools[5].val = board.color;
    tools[5].invalidate();
    diamBar.value = board.size();
    alphaBar.value = board.alpha();
    diamText.setText(board.size() + " px");
    alphaText.setText(board.alpha() + "%");
    for (View v : new View[] {diamText, diamBar, alphaText, alphaBar}) {
      v.setEnabled(m != 7 && m != 8);
      v.setAlpha(v.isEnabled() ? 1 : .33f);
      v.invalidate();
    }
  }

  void step(boolean back) {
    if (doc == null || board.live || board.locked) return;
    doc.step(back);
    changed();
  }

  final Runnable later = this::save;

  void changed() {
    if (doc == null) return;
    board.invalidate();
    update();
    main.removeCallbacks(later);
    main.postDelayed(later, 1500);
  }

  void save() {
    if (saving || doc == null || isDestroyed()) return;
    main.removeCallbacks(later);
    if (board.live) {
      main.postDelayed(later, 650);
      return;
    }
    if (doc.saved == doc.version) {
      finishPending();
      return;
    }
    saving = true;
    Meter.begin(Meter.SAVE);
    update();
    final Sheet live = doc;
    try {
      Sheet.Save snap = live.new Save();
      io.execute(
          () -> {
            try {
              snap.write();
              main.post(
                  () -> {
                    saving = false;
                    Meter.end(Meter.SAVE);
                    snap.confirm();
                    rememberArt(live);
                    if (!isFinishing() && !isDestroyed() && doc == live) {
                      update();
                      if (doc.version != doc.saved) save();
                      else finishPending();
                    }
                  });
            } catch (Exception | OutOfMemoryError e) {
              main.post(this::saveFailed);
            }
          });
    } catch (Exception | OutOfMemoryError e) {
      saveFailed();
    }
  }

  void after(Runnable r) {
    if (pending != null || board == null) return;
    board.finish(true);
    board.prefs();
    board.locked = true;
    pending = r;
    if (doc.saved != doc.version || saving) showBusy("Salvando…");
    save();
  }

  void finishPending() {
    if (pending == null) return;
    Runnable done = pending;
    pending = null;
    board.locked = false;
    hideBusy();
    done.run();
  }

  void saveFailed() {
    saving = false;
    pending = null;
    hideBusy();
    if (doc == null || isDestroyed()) return;
    board.locked = false;
    doc.reset();
    update();
    status.setText("Falha ao salvar");
    toast("Confira o espaço livre e toque em Salvar agora.");
  }

  void leave() {
    after(
        () -> {
          offset = 0;
          gallery();
        });
  }

  void rename() {
    ask(
        "Nome do desenho",
        doc.title,
        s -> {
          doc.title = s;
          doc.version++;
          changed();
        });
  }

  void brushes() {
    Pop p = new Pop("Pincéis");
    for (int i = 0; i < 6; i++) {
      final int k = i;
      LinearLayout line = add(p.body, pad(row(), 14, 0), W, 56);
      gap(p.body, 6);
      boolean sel = k == board.mode;
      touch(
          line,
          sel ? LIME : BLOCK,
          12,
          () -> {
            p.close();
            board.tool(k);
          });
      add(line, one(Board.names[i], 16, sel ? BG : TXT, true), 103, W);
      gap(line, 8);
      put(
          line,
          new View(this) {
            final Paint pen = new Paint(3);

            protected void onDraw(Canvas c) {
              int w = getWidth(), h = getHeight();
              float last = 0;
              pen.setStrokeCap(k == 2 ? Paint.Cap.SQUARE : Paint.Cap.ROUND);
              Random random = new Random(124);
              int tone = sel ? BG : TXT;
              for (int j = 0; j < w; j++) {
                float x = (float) j / w;
                float y = h * (.5f - .19f * (float) Math.sin(7 * x - .45f));
                float amp = (float) Math.sin(x * Math.PI);
                if (j > dp(12) && j < w - dp(12)) {
                  pen.setColor(tone);
                  if (k == 5) {
                    if (j % dp(6) == 0)
                      for (int u = -1; u <= 1; u++) c.drawCircle(j, y + u * dp(6), dp(2), pen);
                  } else if (k == 4) {
                    pen.setAlpha(13);
                    for (int n = 1; n <= 5; n++) c.drawCircle(j, y, dp(2 + n * 2), pen);
                  } else if (k == 1) {
                    pen.setAlpha(130);
                    for (int n = 0; n < 9; n++)
                      c.drawPoint(j, y + (random.nextFloat() - .5f) * dp(7), pen);
                  } else {
                    pen.setStrokeWidth(dp(k == 0 ? 3 : k == 2 ? 14 : 1 + 13 * amp));
                    pen.setAlpha(k == 2 ? 150 : 255);
                    c.drawLine(j - 1, last, j, y, pen);
                  }
                }
                last = y;
              }
            }
          },
          0,
          W,
          1);
    }
    p.note(
        "O pincel varia com o movimento da mão. A retícula cria pontos para sombrear quadrinhos.");
    p.show();
  }

  void shapes() {
    Pop p = new Pop("Formas");
    for (int i = 9; i < 12; i++) {
      int k = i;
      p.action(Board.names[k], () -> board.tool(k));
    }
    p.show();
  }

  void bucket() {
    Pop p = new Pop("Balde");
    TextView t = p.note("Tolerância de cor  ·  " + board.tolerance);
    add(
        p.body,
        new Bar(
            "Tolerância",
            0,
            100,
            board.tolerance,
            (v, end) -> {
              board.tolerance = v;
              t.setText("Tolerância de cor  ·  " + v);
            }),
        W,
        50);
    p.note(
        "O preenchimento fica na camada selecionada. Use como limite os contornos da camada atual"
            + " ou de todas as camadas visíveis.");
    p.action(board.all ? "Todas as visíveis   ✓" : "Todas as visíveis", () -> board.all = true);
    p.action(!board.all ? "Camada atual   ✓" : "Camada atual", () -> board.all = false);
    p.show();
  }

  void options() {
    Pop p = new Pop("Opções de desenho");
    TextView value = p.note("Estabilização do traço  ·  " + board.smooth);
    add(
        p.body,
        new Bar(
            "Estabilização",
            0,
            10,
            board.smooth,
            (v, end) -> {
              board.smooth = v;
              value.setText("Estabilização do traço  ·  " + v);
            }),
        W,
        46);
    p.action(
        "Ocultar ferramentas",
        () -> {
          compact = true;
          editor();
        });
    p.action(
        board.grid ? "Esconder grade" : "Mostrar grade",
        () -> {
          board.grid = !board.grid;
          board.invalidate();
        });
    p.action(
        board.flip ? "Voltar à vista original" : "Espelhar visualização",
        () -> {
          board.flip = !board.flip;
          board.invalidate();
        });
    p.action("Ajustes da caneta", this::penSettings);
    p.action("Renomear desenho", this::rename);
    p.action("Como desenhar", this::help);
    p.action("Salvar e ir para o início", () -> after(this::home));
    p.show();
  }

  void penSettings() {
    Pop p = new Pop("Caneta");
    p.note(
        "Se a sua caneta funciona como um dedo, mantenha o toque ligado. A pressão só varia se o"
            + " aparelho identificar uma caneta digital compatível.");
    p.action(
        board.pressure ? "Desligar pressão" : "Ativar pressão",
        () -> board.pressure = !board.pressure);
    p.action(
        board.penOnly ? "Aceitar toque e caneta" : "Aceitar só caneta digital",
        () -> {
          board.penOnly = !board.penOnly;
          if (board.penOnly) toast("Se o traço sumir, ative o toque neste menu.");
        });
    p.action(
        board.guard ? "Mão apoiada não atrapalha   ·   Sim" : "Mão apoiada não atrapalha   ·   Não",
        () -> {
          board.guard = !board.guard;
          board.prefs();
        });
    p.show();
  }

  void layers() {
    Pop p = new Pop("Camadas  ·  " + doc.layers.size() + " / " + doc.max);
    for (int j = doc.layers.size() - 1; j >= 0; j--) {
      final int i = j;
      Sheet.L layer = doc.layers.get(i);
      LinearLayout line = add(p.body, pad(row(), 4, 0), W, 60);
      touch(
          line,
          j == doc.at ? 0xff304b51 : BLOCK,
          12,
          () -> {
            if (doc.at != i) {
              doc.at = i;
              doc.version++;
              changed();
            }
            p.close();
            layers();
          });
      add(
          line,
          ic(
              layer.on ? "eye" : "hidden",
              layer.on ? "Ocultar" : "Mostrar",
              () -> {
                Sheet.Layout l = doc.new Layout(false);
                layer.on = !layer.on;
                doc.record(l);
                changed();
                p.close();
                layers();
              }),
          42,
          W);
      ImageView picture = add(line, new ImageView(this), 44, 44);
      picture.setBackgroundColor(0xffe8edf4);
      picture.setImageBitmap(layer.b);
      gap(line, 10);
      put(line, one(layer.name, 15, doc.at == i ? LIME : TXT, true), 0, W, 1);
      add(
          line,
          ic(
              "more",
              "Opções da camada",
              () -> {
                if (doc.at != i) {
                  doc.at = i;
                  doc.version++;
                  changed();
                }
                p.close();
                layerMenu();
              }),
          44,
          W);
      gap(p.body, 6);
    }
    Sheet.L current = doc.now();
    int level = Math.round(current.alpha * 100f / 255);
    TextView t = p.note("Opacidade  ·  " + level + "%");
    final Sheet.Layout[] previous = new Sheet.Layout[1];
    add(
        p.body,
        new Bar(
            "Opacidade da camada",
            0,
            100,
            level,
            (v, end) -> {
              if (previous[0] == null) previous[0] = doc.new Layout(false);
              current.alpha = Math.round(v * 2.55f);
              t.setText("Opacidade  ·  " + v + "%");
              board.invalidate();
              if (end) {
                doc.record(previous[0]);
                previous[0] = null;
                changed();
              }
            }),
        W,
        44);
    LinearLayout actions = add(p.body, row(), W, 48);
    Icon a =
        add(
            actions,
            ic(
                "down",
                "Mover para baixo",
                () -> {
                  doc.shift(-1);
                  changed();
                  p.close();
                  layers();
                }),
            48,
            W);
    a.setEnabled(doc.at > 0);
    Icon b =
        add(
            actions,
            ic(
                "up",
                "Mover para cima",
                () -> {
                  doc.shift(1);
                  changed();
                  p.close();
                  layers();
                }),
            48,
            W);
    b.setEnabled(doc.at < doc.layers.size() - 1);
    gap(actions, 8);
    put(
        actions,
        btn(
            "+  Camada",
            LIME,
            () -> {
              if (!hasSpace()) return;
              p.close();
              addLayer(false);
            }),
        0,
        W,
        1);
    p.action(
        "Adicionar imagem",
        () -> {
          if (hasSpace()) pick(true);
        });
    p.action(
        doc.paper ? "Deixar o fundo transparente" : "Usar papel branco",
        () -> {
          Sheet.Layout l = doc.new Layout(false);
          doc.paper = !doc.paper;
          doc.record(l);
          changed();
        });
    p.show();
  }

  boolean hasSpace() {
    if (doc.layers.size() < doc.max) return true;
    toast("Limite de " + doc.max + " camadas neste aparelho");
    return false;
  }

  void addLayer(boolean copy) {
    if (!hasSpace()) return;
    try {
      String name =
          copy
              ? "Cópia de " + doc.now().name.substring(0, Math.min(32, doc.now().name.length()))
              : "Camada " + (doc.layers.size() + 1);
      Sheet.L old = doc.now();
      doc.add(copy ? old.b.copy(Bitmap.Config.ARGB_8888, true) : Sheet.blank(doc.w, doc.h), name);
      if (copy) doc.now().alpha = old.alpha;
      changed();
      layers();
    } catch (OutOfMemoryError e) {
      doc.reset();
      toast("Pouca memória para esta camada");
    }
  }

  void layerMenu() {
    Pop p = new Pop(doc.now().name);
    p.action(
        "Renomear camada",
        () ->
            ask(
                "Nome da camada",
                doc.now().name,
                s -> {
                  Sheet.Layout l = doc.new Layout(false);
                  doc.now().name = s;
                  doc.record(l);
                  changed();
                  layers();
                }));
    p.action("Duplicar camada", () -> addLayer(true));
    p.action(
        "Limpar camada",
        () ->
            confirm(
                "Limpar camada?",
                "Os traços desta camada serão apagados.",
                "Limpar",
                () -> {
                  try {
                    doc.clear();
                    changed();
                  } catch (OutOfMemoryError e) {
                    doc.reset();
                    toast("Pouca memória para limpar");
                  }
                }));
    if (doc.layers.size() > 1)
      p.action(
              "Excluir camada",
              () ->
                  confirm(
                      "Remover camada?",
                      "A camada “" + doc.now().name + "” sairá do desenho.",
                      "Remover",
                      () -> {
                        doc.remove();
                        changed();
                        layers();
                      }))
          .setTextColor(PEACH);
    p.action("Voltar às camadas", this::layers);
    p.show();
  }

  void useColor(int tone) {
    if (board == null) return;
    int i = 0;
    while (i < recent.length - 1 && recent[i] != tone) i++;
    for (; i > 0; i--) recent[i] = recent[i - 1];
    recent[0] = tone;
    SharedPreferences.Editor e = pref.edit();
    for (int n = 0; n < recent.length; n++) e.putInt("hist" + n, recent[n]);
    e.apply();
    board.color = tone;
    if (board.mode == 6 || board.mode == 8) board.tool(board.prev);
    board.prefs();
    update();
  }

  static String hex(int tone) {
    return String.format(Locale.US, "#%06X", tone & 0xffffff);
  }

  class Spectrum extends View {
    Paint p = new Paint(3);
    final float[] hsv = new float[3];
    Runnable notify;
    LinearGradient sat, shade, hue;

    Spectrum() {
      super(Studio.this);
      Color.colorToHSV(board.color, hsv);
      setContentDescription("Saturação, brilho e matiz");
    }

    void setup() {
      int w = getWidth(), h = getHeight() - dp(40);
      sat =
          new LinearGradient(
              0,
              0,
              w,
              0,
              Color.WHITE,
              Color.HSVToColor(new float[] {hsv[0], 1, 1}),
              Shader.TileMode.CLAMP);
      shade = new LinearGradient(0, 0, 0, h, 0, Color.BLACK, Shader.TileMode.CLAMP);
      hue =
          new LinearGradient(
              0,
              0,
              w,
              0,
              new int[] {
                Color.RED,
                Color.YELLOW,
                Color.GREEN,
                Color.CYAN,
                Color.BLUE,
                Color.MAGENTA,
                Color.RED
              },
              null,
              Shader.TileMode.CLAMP);
    }

    protected void onSizeChanged(int w, int h, int u, int v) {
      setup();
    }

    void point(Canvas c, float x, float y) {
      p.setShader(null);
      p.setStyle(Paint.Style.STROKE);
      p.setColor(BG);
      p.setStrokeWidth(dp(5));
      c.drawCircle(x, y, dp(8), p);
      p.setColor(Color.WHITE);
      p.setStrokeWidth(dp(2));
      c.drawCircle(x, y, dp(8), p);
    }

    protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight() - dp(40);
      p.setStyle(Paint.Style.FILL);
      p.setShader(sat);
      c.drawRect(0, 0, w, h, p);
      p.setShader(shade);
      c.drawRect(0, 0, w, h, p);
      p.setShader(hue);
      c.drawRect(0, h + dp(12), w, h + dp(36), p);
      point(c, hsv[1] * w, h * (1 - hsv[2]));
      point(c, hsv[0] * w / 360, h + dp(24));
    }

    boolean bar;

    public boolean onTouchEvent(MotionEvent e) {
      int a = e.getActionMasked();
      getParent().requestDisallowInterceptTouchEvent(a != 1 && a != 3);
      if (a == 3) return true;
      float h = getHeight() - dp(40);
      if (a == 0) bar = e.getY() > h + dp(5);
      float x = Math.min(1, Math.max(0, e.getX() / getWidth()));
      if (bar) {
        hsv[0] = 359.99f * x;
        setup();
      } else {
        hsv[1] = x;
        hsv[2] = 1 - Math.min(1, Math.max(0, e.getY() / h));
      }
      invalidate();
      notify.run();
      return true;
    }
  }

  void swatches(LinearLayout body, int[] colors, Spectrum s) {
    LinearLayout r = add(body, row(), W, 42);
    for (int tone : colors) {
      Icon i =
          put(
              r,
              ic(
                  "color",
                  hex(tone),
                  () -> {
                    Color.colorToHSV(tone, s.hsv);
                    s.setup();
                    s.invalidate();
                    s.notify.run();
                  }),
              0,
              W,
              1);
      i.val = tone;
      i.side = 38;
    }
  }

  void colors() {
    Pop p = new Pop("Cor do traço");
    Spectrum s = add(p.body, new Spectrum(), W, land ? 160 : 224);
    gap(p.body, 10);
    LinearLayout preview = add(p.body, row(), W, 50);
    View sw = add(preview, new View(this), 62, 44);
    gap(preview, 8);
    TextView code =
        put(
            preview,
            btn(
                "",
                BLOCK,
                () ->
                    ask(
                        "Cor em hexadecimal",
                        hex(Color.HSVToColor(s.hsv)),
                        v -> {
                          try {
                            String k = v.startsWith("#") ? v.substring(1) : v;
                            if (!k.matches("[0-9a-fA-F]{6}")) throw new IllegalArgumentException();
                            Color.colorToHSV(Color.parseColor("#" + k), s.hsv);
                            s.setup();
                            s.invalidate();
                            s.notify.run();
                          } catch (Exception ex) {
                            toast("Digite 6 caracteres, como FF9050");
                          }
                        })),
            0,
            W,
            1);
    s.notify =
        () -> {
          int x = Color.HSVToColor(s.hsv);
          code.setText(hex(x));
          sw.setBackground(shape(x, 10, LINE));
        };
    s.notify.run();
    p.note("Recentes");
    swatches(p.body, recent, s);
    gap(p.body, 8);
    swatches(
        p.body,
        new int[] {
          0xff000000,
          0xff31394d,
          0xff768ba1,
          0xffbccad8,
          0xffffffff,
          0xffffe1bf,
          0xffc17b55,
          0xff6f3c37
        },
        s);
    swatches(
        p.body,
        new int[] {
          0xfff33850,
          0xffff8629,
          0xffffda32,
          0xff70d247,
          0xff10c0ad,
          0xff3473ff,
          0xff9036f9,
          0xffff56cb
        },
        s);
    gap(p.body, 12);
    pair(
        p.body,
        "Cancelar",
        p::close,
        "Usar cor",
        () -> {
          p.close();
          useColor(Color.HSVToColor(s.hsv));
        });
    p.show();
  }

  static final int IMAGE = 21, PROJECT = 22, OUT = 23;
  File outgoing;
  boolean asPng;

  void pick(boolean image) {
    String mime = image ? "image/*" : "*/*";
    int req = image ? IMAGE : PROJECT;
    for (String act : new String[] {Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_GET_CONTENT}) {
      try {
        startActivityForResult(
            new Intent(act).addCategory(Intent.CATEGORY_OPENABLE).setType(mime), req);
        return;
      } catch (Exception ex) {
      }
    }
    toast("Não encontrei um seletor de arquivos.");
  }

  void downloads() {
    Pop p = new Pop("Salvar e exportar");
    p.note(doc.w + " × " + doc.h + " px   ·   " + doc.layers.size() + " camada(s)");
    p.action("Salvar agora", () -> after(() -> toast("Salvo em Desenhos")));
    p.action("Exportar imagem PNG", () -> after(() -> send(doc.file, doc.title, true)));
    p.action("Exportar projeto com camadas", () -> after(() -> export(doc.file, doc.title)));
    p.note(
        "Para continuar editando em outro aparelho, guarde o arquivo .cpstudio. O PNG reúne todas"
            + " as camadas visíveis em uma imagem.");
    p.show();
  }

  void export(File f, String title) {
    send(f, title, false);
  }

  void send(File file, String title, boolean png) {
    outgoing = file;
    asPng = png;
    String base =
        title.replaceAll("[^a-zA-Z0-9 À-ÿ_-]", "_")
            + "_"
            + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
    String ext = png ? ".png" : Sheet.EXT;
    if (Build.VERSION.SDK_INT <= 22) {
      try {
        File folder =
            new File(
                Environment.getExternalStoragePublicDirectory(
                    png ? Environment.DIRECTORY_PICTURES : Environment.DIRECTORY_DOWNLOADS),
                "CloudPanels");
        if (folder.isDirectory() || folder.mkdirs()) {
          File f = new File(folder, base + ext);
          int n = 0;
          while (f.exists()) f = new File(folder, base + "_" + (++n) + ext);
          writeTo(null, f);
          return;
        }
      } catch (Exception e) {
      }
    }
    Intent ask =
        new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(png ? "image/png" : "application/octet-stream")
            .putExtra(Intent.EXTRA_TITLE, base + ext);
    try {
      startActivityForResult(ask, OUT);
    } catch (Exception ex) {
      toast("O aparelho não abriu o seletor para exportar.");
    }
  }

  void writeTo(Uri dest, File f) {
    final File source = outgoing;
    final boolean png = asPng;
    if (source == null || !source.isFile() || png && doc == null) {
      toast("Abra o desenho e exporte outra vez.");
      return;
    }
    showBusy("Exportando…");
    try {
      final Bitmap image = png ? doc.flatten(1600) : null;
      io.execute(
          () -> {
            boolean done = false;
            try (OutputStream out =
                f != null
                    ? new FileOutputStream(f)
                    : getContentResolver().openOutputStream(dest, "w")) {
              Sheet.ok(out != null);
              if (png) Sheet.ok(image.compress(Bitmap.CompressFormat.PNG, 100, out));
              else
                try (FileInputStream in = new FileInputStream(source)) {
                  Sheet.copy(in, out, 34 * Sheet.M);
                }
              out.flush();
              done = true;
            } catch (Exception | OutOfMemoryError e) {
              done = false;
              if (f != null) f.delete();
            } finally {
              if (image != null) image.recycle();
            }
            if (done && png && f != null)
              try {
                MediaScannerConnection.scanFile(
                    this, new String[] {f.getPath()}, new String[] {"image/png"}, null);
              } catch (Exception ignored) {
              }
            String msg =
                done
                    ? (f == null
                        ? "Arquivo exportado"
                        : "Salvo em " + (png ? "Pictures" : "Download") + "/CloudPanels")
                    : "Falha ao exportar. Confira o espaço disponível.";
            main.post(
                () -> {
                  hideBusy();
                  if (!isDestroyed()) toast(msg);
                });
          });
    } catch (OutOfMemoryError e) {
      hideBusy();
      toast("Memória insuficiente para exportar. Feche e reabra o desenho.");
    }
  }

  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (result != RESULT_OK || data == null || data.getData() == null) return;
    Uri uri = data.getData();
    if (request == PROJECT) {
      load(
          () -> {
            File tmp = File.createTempFile("projeto_", ".tmp", getCacheDir());
            try {
              try (InputStream in = getContentResolver().openInputStream(uri);
                  OutputStream out = new FileOutputStream(tmp)) {
                Sheet.ok(in != null);
                Sheet.copy(in, out, 34 * Sheet.M);
              }
              return Sheet.read(folder, tmp, true);
            } finally {
              tmp.delete();
            }
          });
    } else if (request == IMAGE && doc != null) {
      Sheet target = doc;
      showBusy("Lendo imagem…");
      io.execute(
          () -> {
            try {
              Bitmap b = Sheet.photo(this, uri, target.w, target.h);
              main.post(
                  () -> {
                    hideBusy();
                    if (!isDestroyed() && target == doc && hasSpace()) {
                      target.add(b, "Imagem");
                      changed();
                    }
                  });
            } catch (Exception | OutOfMemoryError e) {
              main.post(
                  () -> {
                    hideBusy();
                    if (!isDestroyed()) toast("Tente uma imagem menor, em PNG ou JPG.");
                  });
            }
          });
    } else if (request == OUT) writeTo(uri, null);
  }
}
