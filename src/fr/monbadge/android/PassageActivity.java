package fr.monbadge.android;
import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.Color;

/** Private, transient NFC-field animation. Does not dismiss the keyguard. */
public final class PassageActivity extends Activity {
    private final Handler timer=new Handler(Looper.getMainLooper());
    @Override public void onCreate(Bundle state){
        super.onCreate(state);setShowWhenLocked(true);setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setNavigationBarColor(0xff0a0712);getWindow().setStatusBarColor(0xff0a0712);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setGravity(Gravity.CENTER);root.setPadding(35,0,35,0);root.setBackground(new WalletBackground(getResources()));
        TextView label=new TextView(this);label.setText(getIntent().getBooleanExtra("test",false)?"Test de l’animation":"Lecteur détecté");label.setTextColor(Color.WHITE);label.setTextSize(25);label.setGravity(Gravity.CENTER);root.addView(label);
        CardFace card=new CardFace(this);card.privacy();card.show(null,true);root.addView(card,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);root.setAlpha(0);root.setTranslationY(55);root.animate().alpha(1).translationY(0).setDuration(380).start();
        timer.postDelayed(card::passage,300);timer.postDelayed(()->{root.animate().alpha(0).setDuration(350).withEndAction(this::finish).start();},2400);
        root.setOnClickListener(v->finish());
    }
    @Override protected void onDestroy(){timer.removeCallbacksAndMessages(null);super.onDestroy();}
}
