package fr.monbadge.android;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.nfc.*;
import android.nfc.tech.NfcA;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.text.InputFilter;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MainActivity extends Activity {
    static volatile boolean visible;
    private static final int BG=0xff080b11, PANEL=0xff141922, MINT=0xffbad8ff, WHITE=0xfff3f5fa, MUTED=0xff929baa;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicBoolean scanClaimed = new AtomicBoolean();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Badge> cards = new ArrayList<>();
    private Vault vault;
    private LinearLayout root, list;

    private NfcAdapter adapter;
    private AlertDialog scanDialog;
    private boolean ready, saving, resumed, scanning;
    private String query = "";
    private int scanGeneration;
    private TextView nfcState;
    private CardFace cardFace;
    private Button present;
    private AlertDialog deck;
    private final Runnable tick=new Runnable(){public void run(){if(resumed){refreshNfc();handler.postDelayed(this,15000);}}};
    private final BroadcastReceiver nfcChanged=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(NfcSessionService.TOUCH.equals(i.getAction())){cardFace.passage();nfcState.setText("Lecteur détecté");handler.postDelayed(()->refreshNfc(),2600);}else refreshNfc();}};
    private final Runnable scanTimeout = () -> { stopScan(); message("Lecture terminée. Tu peux réessayer."); };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setNavigationBarColor(BG);
        getWindow().setStatusBarColor(BG);
        if (state != null) query = state.getString("query", "");
        vault = new Vault(this);
        try { adapter = NfcAdapter.getDefaultAdapter(this); } catch (RuntimeException ignored) { }
        home();
        IntentFilter events=new IntentFilter(NfcSessionService.CHANGED);events.addAction(NfcSessionService.TOUCH);
        registerReceiver(nfcChanged,events,Context.RECEIVER_NOT_EXPORTED);
        worker.execute(() -> {
            try {
                List<Badge> loaded = vault.read();
                ui(() -> { cards.addAll(loaded); ready=true;renderCards();Plan.reconcile(this); });
            } catch (Exception e) { ui(() -> error("Le coffre n’a pas pu être ouvert. Les données existantes sont conservées.\n\n" + e.getClass().getSimpleName())); }
        });
    }
    @Override protected void onResume() { super.onResume();visible=true; resumed=true;handler.removeCallbacks(tick);handler.post(tick);if(ready)Plan.reconcile(this); }
    @Override protected void onPause() { visible=false;resumed=false;handler.removeCallbacks(tick); stopScan(); super.onPause(); }
    @Override protected void onDestroy() { unregisterReceiver(nfcChanged);handler.removeCallbacksAndMessages(null); worker.shutdown(); super.onDestroy(); }
    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); out.putString("query", query); }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private void ui(Runnable r) { runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) r.run(); }); }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable s = new GradientDrawable(); s.setColor(color); s.setCornerRadius(dp(radius)); return s;
    }
    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); t.setLineSpacing(dp(3), 1); return t;
    }
    private void gap(LinearLayout box, int size) { View v=new View(this); box.addView(v, new LinearLayout.LayoutParams(1, dp(size))); }
    private Button button(String value, boolean primary, Runnable click) {
        Button b = new Button(this); b.setText(value); b.setTextSize(15); b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(WHITE);
        GradientDrawable surface=primary?new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff6429d8,0xffab3d9d,0xfff27d91}):shape(0xff17111e,22);
        surface.setCornerRadius(dp(22));surface.setStroke(dp(1),primary?0x50ffd5ef:0x26e6cfff);b.setBackground(surface);
        b.setMinHeight(dp(52)); b.setMinimumHeight(dp(52)); b.setPadding(dp(16),dp(10),dp(16),dp(10));
        b.setOnClickListener(v -> click.run());
        b.setLayoutParams(new LinearLayout.LayoutParams(-1, -2)); return b;
    }
    private LinearLayout panel() {
        LinearLayout p=new LinearLayout(this); p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(20),dp(20),dp(20),dp(20)); p.setBackground(shape(PANEL, 24));
        p.setLayoutParams(new LinearLayout.LayoutParams(-1,-2)); return p;
    }
    private void home() {
        root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new WalletBackground(getResources()));
        root.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets edges=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            root.setPadding(edges.left+dp(22),edges.top+dp(12),edges.right+dp(22),edges.bottom+dp(16));return insets;
        });
        setContentView(root);
        LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo=text("Mon badge",22,WHITE);logo.setTypeface(Typeface.create("sans-serif-medium",0));
        head.addView(logo,new LinearLayout.LayoutParams(0,-2,1));
        Button settings=button("⚙",false,this::settings);settings.setContentDescription("Réglages");
        head.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(head);
        gap(root,8);
        gap(root,4);cardFace=new CardFace(this);cardFace.setOnClickListener(v->{Badge b=chosen();if(b!=null)detail(b);else addBadge();});
        root.addView(cardFace,new LinearLayout.LayoutParams(-1,0,1));gap(root,2);
        nfcState=text("Chargement…",14,MUTED);nfcState.setGravity(Gravity.CENTER);root.addView(nfcState);gap(root,8);
        present=button("Activer la détection",true,()->{
            if(!canEdit())return;
            stopScan();
            if(!NfcSessionService.listening && (adapter==null || !adapter.isEnabled())){
                startActivity(new Intent(Settings.ACTION_NFC_SETTINGS));
                return;
            }
            Plan.setListening(this,!NfcSessionService.listening);
            refreshNfc();
        });
        LinearLayout controls=new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams column=new LinearLayout.LayoutParams(-1,-2);
        column.gravity=Gravity.CENTER_HORIZONTAL;
        root.addView(controls,column);
        cardFace.addOnLayoutChangeListener((view,l,t,r,b,ol,ot,oright,ob)->{
            int width=cardFace.faceWidth();
            if(width>0 && controls.getLayoutParams().width!=width)
                controls.post(()->{column.width=cardFace.faceWidth();controls.setLayoutParams(column);});
        });
        present.setMinHeight(dp(62));controls.addView(present);gap(controls,14);
        LinearLayout actions=new LinearLayout(this);
        Button badges=button("Mes badges",false,this::showBadges),add=button("+  Ajouter",false,this::addBadge);
        LinearLayout.LayoutParams half=new LinearLayout.LayoutParams(0,dp(54),1);
        actions.addView(badges,half);View spacer=new View(this);actions.addView(spacer,new LinearLayout.LayoutParams(dp(12),1));
        actions.addView(add,new LinearLayout.LayoutParams(0,dp(54),1));controls.addView(actions);

    }
    private Badge chosen(){
        String id=Plan.card(this);for(Badge b:cards)if(b.id.equals(id))return b;
        return cards.isEmpty()?null:cards.get(0);
    }
    private void addBadge(){
        if(!canEdit())return;
        new AlertDialog.Builder(this).setTitle("Ajouter un badge")
            .setItems(new String[]{"Scanner","Saisir un identifiant"},(d,which)->{if(which==0)startScan();else edit(null,"");}).show();
    }
    private void showBadges(){
        if(!canEdit())return;
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(16),dp(8),dp(16),dp(16));
        list=content;ScrollView scroll=new ScrollView(this);scroll.addView(content);
        deck=new AlertDialog.Builder(this).setTitle("Mes badges").setView(scroll).setNegativeButton("Fermer",null).create();
        deck.setOnDismissListener(d->{list=null;deck=null;});renderCards();deck.show();
    }
    private String scheduleLabel(){
        if(!Plan.enabled(this))return "Horaires désactivés";
        if(!Plan.exact(this))return "Horaires · autorisation requise";

        return "Horaires actifs · "+Plan.label(this);
    }
    private boolean lockEnabled(){
        return Plan.prefs(this).getBoolean("lock_effect",true) && Settings.canDrawOverlays(this);
    }
    private void settings(){
        String lock="Écran verrouillé · "+(lockEnabled()?"activé":"désactivé");
        String[] options={scheduleLabel(),lock,"Tester dans 8 secondes","Dernière détection"};
        new AlertDialog.Builder(this).setTitle("Réglages").setItems(options,(dialog,index)->{
            switch(index){
                case 0 -> scheduleSettings();
                case 1 -> lockEffect();
                case 2 -> testAnimation();
                case 3 -> {
                    long time=Plan.prefs(this).getLong("lastField",0);
                    message(time==0?"Aucun lecteur détecté":java.text.DateFormat.getDateTimeInstance().format(new Date(time)));
                }
            }
        }).show();
    }
    private void testAnimation(){
        if(!lockEnabled()){lockEffect();return;}
        startForegroundService(new Intent(this,NfcSessionService.class).setAction(NfcSessionService.TEST));
        message("Verrouille le téléphone. Test dans 8 secondes.");
    }
    private void lockEffect(){
        new AlertDialog.Builder(this).setTitle("Écran verrouillé")
            .setMessage("Afficher la carte à proximité d’un lecteur NFC, même écran éteint. Autorise Mon badge à apparaître par-dessus les autres applis.")
            .setNegativeButton("Désactiver",(d,w)->Plan.prefs(this).edit().putBoolean("lock_effect",false).apply())
            .setPositiveButton("Activer",(d,w)->{
                Plan.prefs(this).edit().putBoolean("lock_effect",true).apply();
                if(!Settings.canDrawOverlays(this))try{
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+getPackageName())));
                }catch(ActivityNotFoundException e){error("Autorise l’affichage par-dessus les autres applications dans Android.");}
            }).show();
    }
    private void scheduleSettings(){
        SharedPreferences p=Plan.prefs(this);Hours current=Plan.hours(this);
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(24),dp(8),dp(24),dp(12));
        Switch enabled=new Switch(this);enabled.setText("Automatique");enabled.setTextColor(WHITE);enabled.setChecked(Plan.enabled(this));form.addView(enabled);gap(form,18);
        LinearLayout days=new LinearLayout(this);CheckBox[] checks=new CheckBox[7];String[] letters={"L","M","M","J","V","S","D"};
        for(int i=0;i<7;i++){CheckBox check=new CheckBox(this);check.setButtonDrawable(null);check.setText(letters[i]);check.setGravity(Gravity.CENTER);check.setTextColor(WHITE);check.setBackground(shape(PANEL,8));
            check.setTextSize(13);check.setPadding(0,0,0,0);check.setMinWidth(0);check.setMinimumWidth(0);check.setChecked((current.days&(1<<i))!=0);
            final int day=i;check.setContentDescription(new String[]{"Lundi","Mardi","Mercredi","Jeudi","Vendredi","Samedi","Dimanche"}[i]);check.setTextColor(check.isChecked()?MINT:MUTED);
            check.setOnCheckedChangeListener((b,on)->check.setTextColor(on?MINT:MUTED));checks[i]=check;days.addView(check,new LinearLayout.LayoutParams(0,dp(46),1));}
        form.addView(days);gap(form,18);
        int[] times={current.start,current.end};Button from=button(Hours.time(times[0]),false,()->{}),to=button(Hours.time(times[1]),false,()->{});
        from.setOnClickListener(v->new TimePickerDialog(this,(picker,h,m)->{times[0]=h*60+m;from.setText(Hours.time(times[0]));},times[0]/60,times[0]%60,true).show());
        to.setOnClickListener(v->new TimePickerDialog(this,(picker,h,m)->{times[1]=h*60+m;to.setText(Hours.time(times[1]));},times[1]/60,times[1]%60,true).show());
        form.addView(from);gap(form,8);form.addView(to);gap(form,16);
        form.addView(text("La détection s’arrête à l’heure de fin.",12,MUTED));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Horaires").setView(form).setNegativeButton("Annuler",null).setPositiveButton("Enregistrer",null).create();
        dialog.setOnShowListener(x->dialog.getButton(-1).setOnClickListener(v->{
            int mask=0;for(int i=0;i<7;i++)if(checks[i].isChecked())mask|=1<<i;
            try{new Hours(mask,times[0],times[1]);}catch(IllegalArgumentException ex){error(ex.getMessage());return;}
            boolean request=enabled.isChecked()&&!Plan.exact(this);
            p.edit().putBoolean("enabled",enabled.isChecked()).putInt("days",mask).putInt("from",times[0]).putInt("to",times[1]).remove("manual").remove("paused").apply();
            dialog.dismiss();Plan.reconcile(this);refreshNfc();if(request)allowAlarms();
        }));dialog.show();
    }
    private void allowAlarms(){
        new AlertDialog.Builder(this).setTitle("Autoriser les horaires")
            .setMessage("Pour démarrer et arrêter la détection aux heures choisies.")
            .setNegativeButton("Plus tard",null).setPositiveButton("Continuer",(d,w)->{
                try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,android.net.Uri.parse("package:"+getPackageName())));}
                catch(ActivityNotFoundException ex){error("Autorisez les alarmes dans les réglages Android.");}
            }).show();
    }
    private EditText field(String hint, String value, boolean uid) {
        EditText e=new EditText(this); e.setTextColor(WHITE); e.setHintTextColor(MUTED); e.setHint(hint); e.setTextSize(16);
        e.setSingleLine(true); e.setText(value); e.setPadding(dp(14),dp(12),dp(14),dp(12)); e.setBackground(shape(0xff1d2532,12));
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | (uid ? android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS : 0));
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO); e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(uid ? 50 : 80)});
        e.setLayoutParams(new LinearLayout.LayoutParams(-1,-2)); return e;
    }
    private boolean canEdit() {
        if(!ready) {message("Le coffre n’est pas disponible.");return false;}
        if(saving) {message("Enregistrement en cours…");return false;} return true;
    }
    private void renderCards() {
        if(chosen()!=null&&!cards.stream().anyMatch(b->b.id.equals(Plan.card(this))))Plan.select(this,chosen().id);
        refreshNfc();
        if(list==null)return;list.removeAllViews();
        if(cards.isEmpty()){list.addView(text("Aucun badge",15,MUTED));return;}
        for(Badge b:cards){
            LinearLayout row=panel();row.addView(text((b.id.equals(Plan.card(this))?"●  ":"○  ")+b.name,18,COLORS[b.color]));
            row.setContentDescription("Choisir "+b.name);row.setFocusable(true);
            row.setOnClickListener(v->{Plan.select(this,b.id);if(deck!=null)deck.dismiss();refreshNfc();Plan.reconcile(this);});
            row.setOnLongClickListener(v->{if(deck!=null)deck.dismiss();detail(b);return true;});
            list.addView(row);gap(list,10);
        }
    }
    private static final int[] COLORS={MINT,0xff94caff,0xffffbf89,0xffdebaff,0xffffa7be};
    private void edit(Badge original, String scanned) {
        LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(22),dp(14),dp(22),dp(6));
        form.addView(text("Nom du badge",13,MUTED));gap(form,6);
        EditText name=field("Maison, bureau…",original==null ? "" : original.name,false);form.addView(name);gap(form,16);
        form.addView(text("Identifiant UID (hexadécimal)",13,MUTED));gap(form,6);
        EditText uid=field("Ex. 01 23 45 67",original==null ? scanned : original.formatted(),true);form.addView(uid);gap(form,10);
        
        Spinner palette=new Spinner(this);
        palette.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Glacier","Indigo","Sable","Lilas","Rose"}));
        palette.setSelection(original==null ? cards.size()%5 : original.color);
        palette.setContentDescription("Couleur du badge");form.addView(palette,-1,dp(52));
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(original==null ? "Nouveau badge" : "Modifier le badge").setView(scroll)
            .setNegativeButton("Annuler",null).setPositiveButton("Enregistrer",null).create();
        dialog.setOnShowListener(x -> {
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if(!canEdit()) return;
                try {
                    Badge changed=new Badge(original==null ? UUID.randomUUID().toString() : original.id,name.getText().toString(),uid.getText().toString(),palette.getSelectedItemPosition());
                    for(Badge b:cards) if(b.uid.equals(changed.uid) && !b.id.equals(changed.id)) {uid.setError("Ce badge est déjà enregistré : " + b.name);return;}
                    List<Badge> updated=new ArrayList<>(cards);
                    if(original!=null) updated.removeIf(b->b.id.equals(original.id)); updated.add(changed);
                    save(updated,dialog);
                } catch(IllegalArgumentException ex) {uid.setError(ex.getMessage());}
            });
        }); dialog.show();
    }
    private void save(List<Badge> updated, AlertDialog dialog) {
        saving=true;dialog.setCancelable(false);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
        worker.execute(() -> {
            try {vault.write(updated);ui(() -> {cards.clear();cards.addAll(updated);saving=false;dialog.dismiss();renderCards();Plan.reconcile(this);message("Enregistré");});}
            catch(Exception e) {ui(() -> {saving=false;dialog.setCancelable(true);dialog.getButton(-1).setEnabled(true);dialog.getButton(-2).setEnabled(true);error("Enregistrement impossible. Les badges précédents sont conservés.");});}
        });
    }
    private void detail(Badge b) {
        new AlertDialog.Builder(this).setTitle(b.name).setItems(new String[]{"Modifier","Supprimer"},(d,which)->{
            if(which==0)edit(b,"");
            else new AlertDialog.Builder(this).setTitle("Supprimer ce badge ?").setNegativeButton("Annuler",null).setPositiveButton("Supprimer",(confirm,w)->{
                if(!canEdit())return;
                List<Badge> updated=new ArrayList<>(cards);updated.removeIf(c->c.id.equals(b.id));
                worker.execute(()->{try{vault.write(updated);ui(()->{cards.clear();cards.addAll(updated);if(cards.isEmpty())Plan.select(this,null);renderCards();Plan.reconcile(this);});}catch(Exception e){ui(()->error("Suppression impossible."));}});
            }).show();
        }).setNegativeButton("Fermer",null).show();
    }
    private void startScan() {
        if(!canEdit()) return;
        if(adapter==null) {error("NFC indisponible sur cet appareil. La saisie manuelle reste disponible.");return;}
        if(!adapter.isEnabled()) {new AlertDialog.Builder(this).setTitle("Active le NFC").setMessage("Active le NFC dans les paramètres, puis relance la lecture.").setPositiveButton("Paramètres",(d,w)->startActivity(new Intent(Settings.ACTION_NFC_SETTINGS))).setNegativeButton("Annuler",null).show();return;}
        stopScan();scanning=true;scanClaimed.set(false);int generation=++scanGeneration;
        scanDialog=new AlertDialog.Builder(this).setTitle("Approche ton badge")
            .setMessage("Place-le contre le dos du téléphone.\n\nLecture de l’identifiant NFC-A uniquement. Aucune écriture sur le badge.")
            .setNegativeButton("Annuler",(d,w)->stopScan()).setOnCancelListener(d->stopScan()).create();scanDialog.show();
        Bundle options=new Bundle();options.putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY,250);
        try {
            adapter.enableReaderMode(this,tag -> {
                if(!scanClaimed.compareAndSet(false,true)) return;
                boolean typeA=NfcA.get(tag)!=null;String uid=Badge.hex(tag.getId());
                ui(()->{if(!resumed || !scanning || generation!=scanGeneration)return;stopScan();
                    if(!typeA){error("Ce badge n’est pas NFC-A.");return;}
                    try{Badge.normalize(uid);for(Badge b:cards)if(b.uid.equals(uid)){detail(b);return;}edit(null,uid);}
                    catch(IllegalArgumentException e){error("Identifiant de longueur non pris en charge.");}
                });
            },NfcAdapter.FLAG_READER_NFC_A | NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,options);
            handler.postDelayed(scanTimeout,30000);
        } catch(RuntimeException e) {stopScan();error("Lecture NFC indisponible. Vérifie que le NFC est activé.");}
    }
    private void stopScan() {
        handler.removeCallbacks(scanTimeout);scanGeneration++;
        if(scanning && adapter!=null)try{adapter.disableReaderMode(this);}catch(RuntimeException ignored){}
        scanning=false;if(scanDialog!=null){AlertDialog old=scanDialog;scanDialog=null;old.dismiss();}
    }
    private void refreshNfc(){
        if(cardFace==null)return;
        boolean active=NfcSessionService.listening && adapter!=null && adapter.isEnabled();
        cardFace.show(chosen(),active);
        String status=active?"◉  Détection active":"En pause";
        if(adapter==null || !adapter.isEnabled())status="NFC désactivé";
        if(NfcSessionService.error!=null)status=NfcSessionService.error;
        nfcState.setText(status);
        nfcState.setTextColor(active?MINT:WHITE);
        present.setText(NfcSessionService.listening?"Mettre en pause":"Activer la détection");
    }
    private void message(String text) {Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
    private void error(String text) {new AlertDialog.Builder(this).setTitle("Mon badge").setMessage(text).setPositiveButton("D’accord",null).show();}
}
