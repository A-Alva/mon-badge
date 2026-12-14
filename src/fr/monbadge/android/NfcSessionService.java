package fr.monbadge.android;

import android.app.*;
import android.content.*;
import android.nfc.NfcAdapter;
import android.nfc.cardemulation.CardEmulation;
import android.os.*;
import android.provider.Settings;

/** Reacts only to the presence of a nearby NFC field. No card data is sent. */
public final class NfcSessionService extends Service {
    static final String CHANGED="fr.monbadge.android.CHANGED";
    static final String TOUCH="fr.monbadge.android.TOUCH";
    static final String TEST="fr.monbadge.android.TEST";
    private static final String PAUSE="fr.monbadge.android.PAUSE";
    private static final String CHANNEL="reader";
    static boolean listening;
    static String error;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private final Runnable expire=()->Plan.reconcile(this);
    private final Runnable test=()->{
        feedback(true);
        if(!Plan.wanted(this)) stopSelf();
    };
    private CardEmulation manager;
    private long lastField=-4000;
    private final CardEmulation.NfcEventCallback events=new CardEmulation.NfcEventCallback(){
        @Override public void onRemoteFieldChanged(boolean present) {
            if(!present || !listening || !Plan.wanted(NfcSessionService.this))return;
            long now=SystemClock.elapsedRealtime();
            if(now-lastField<3200)return;
            lastField=now;
            Plan.prefs(NfcSessionService.this).edit().putLong("lastField",System.currentTimeMillis()).apply();
            feedback(false);
        }
        @Override public void onNfcStateChanged(int state) {
            if(state==NfcAdapter.STATE_OFF || state==NfcAdapter.STATE_ON) broadcast(CHANGED);
        }
    };

    private void broadcast(String action) {
        sendBroadcast(new Intent(action).setPackage(getPackageName()));
    }

    private void feedback(boolean testing) {
        Vibrator vibrator=getSystemService(VibratorManager.class).getDefaultVibrator();
        if(vibrator.hasVibrator()) {
            VibrationEffect effect=VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK);
            vibrator.vibrate(effect,VibrationAttributes.createForUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK));
        }
        if(MainActivity.visible && !testing) {
            broadcast(TOUCH);
            return;
        }
        if(!Plan.prefs(this).getBoolean("lock_effect",true) || !Settings.canDrawOverlays(this))return;
        Intent popup=new Intent(this,PassageActivity.class).putExtra("test",testing);
        popup.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS|Intent.FLAG_ACTIVITY_NO_HISTORY);
        try {
            startActivity(popup);
        } catch(SecurityException e) {
            error="Affichage verrouillé refusé";
            broadcast(CHANGED);
        }
    }

    private Notification notification(boolean testing) {
        NotificationManager notifications=getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(CHANNEL,"Détection NFC",NotificationManager.IMPORTANCE_LOW));
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
        Intent pause=new Intent(this,NfcSessionService.class).setAction(PAUSE);
        PendingIntent stop=PendingIntent.getService(this,1,pause,PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.icon)
            .setContentTitle("Mon badge").setContentIntent(open).setOngoing(true)
            .setContentText(testing?"Test de l’animation":"Détection des lecteurs NFC")
            .addAction(new Notification.Action.Builder(null,"Pause",stop).build()).build();
    }

    @Override public int onStartCommand(Intent intent,int flags,int id) {
        String action=intent==null?null:intent.getAction();
        boolean testing=TEST.equals(action);
        startForeground(11,notification(testing && !listening));
        if(PAUSE.equals(action)) {
            Plan.setListening(this,false);
            stopSelf();
            return START_NOT_STICKY;
        }
        if(testing) {
            timer.removeCallbacks(test);
            PowerManager.WakeLock wake=getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"MonBadge:Test");
            wake.acquire(12000);
            timer.postDelayed(test,8000);
            return START_NOT_STICKY;
        }
        if(!Plan.wanted(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if(!listening) {
            try {
                NfcAdapter adapter=NfcAdapter.getDefaultAdapter(this);
                if(adapter==null)throw new UnsupportedOperationException();
                manager=CardEmulation.getInstance(adapter);
                manager.registerNfcEventCallback(getMainExecutor(),events);
                listening=true;
                error=null;
            } catch(RuntimeException | LinkageError failure) {
                error="Détection NFC indisponible";
                android.util.Log.w("MonBadge",failure.getClass().getSimpleName());
                stopSelf();
                return START_NOT_STICKY;
            }
        }
        timer.removeCallbacks(expire);
        timer.postDelayed(expire,Math.max(100,Plan.deadline(this)-System.currentTimeMillis()));
        broadcast(CHANGED);
        return START_STICKY;
    }
    @Override public void onDestroy() {
        timer.removeCallbacksAndMessages(null);
        if(manager!=null) {
            try {manager.unregisterNfcEventCallback(events);}
            catch(RuntimeException ignored) {}
        }
        listening=false;
        broadcast(CHANGED);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
