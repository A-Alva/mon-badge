package fr.monbadge.android;

import android.app.*;
import android.content.*;
import java.time.*;

final class Plan {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("presentation-plan",0);}
    static Hours hours(Context c){SharedPreferences p=prefs(c);return new Hours(p.getInt("days",31),p.getInt("from",540),p.getInt("to",1110));}
    static Hours.Window window(Context c){return hours(c).at(Instant.now(),ZoneId.systemDefault());}
    static boolean enabled(Context c){return prefs(c).getBoolean("enabled",true);}
    static String card(Context c){return prefs(c).getString("card",null);}
    static boolean exact(Context c){return c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
    static boolean scheduled(Context c) {
        return enabled(c) && exact(c);
    }
    static boolean wanted(Context c) {
        if (prefs(c).getLong("manual",0)>System.currentTimeMillis()) return true;
        return scheduled(c) && window(c).active && prefs(c).getLong("paused",0)<=System.currentTimeMillis();
    }
    static void setListening(Context c, boolean on) {
        Hours.Window current=window(c);
        SharedPreferences.Editor change=prefs(c).edit().remove("manual").remove("paused");
        if (!on) change.putLong("paused",current.until);
        else if (!scheduled(c) || !current.active) {
            long end=current.active ? current.until : System.currentTimeMillis()+120000;
            change.putLong("manual",end);
        }
        change.apply();
        reconcile(c);
    }
    static void select(Context c,String id){prefs(c).edit().putString("card",id).apply();}
    static String label(Context c){
        Hours h=hours(c);String days=h.days==31?"Lun–Ven":h.days==127?"Tous les jours":"Jours personnalisés";
        return days+"  ·  "+Hours.time(h.start)+" – "+Hours.time(h.end);
    }
    static long deadline(Context c) {
        long manual=prefs(c).getLong("manual",0);
        if(manual>System.currentTimeMillis()) return manual;
        return window(c).next;
    }
    static void reconcile(Context c) {
        AlarmManager alarms=c.getSystemService(AlarmManager.class);
        Intent event=new Intent(c,PlanReceiver.class).setAction("fr.monbadge.android.PLAN");
        PendingIntent alarm=PendingIntent.getBroadcast(c,42,event,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        alarms.cancel(alarm);
        if(exact(c) && (enabled(c)||wanted(c))) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline(c), alarm);
            } catch(SecurityException ignored) {
                // Android may revoke exact alarms between the check and the scheduling call.
            }
        }
        Intent service=new Intent(c,NfcSessionService.class);
        if(!wanted(c)) {
            c.stopService(service);
            return;
        }
        try {
            c.startForegroundService(service);
        } catch(IllegalStateException | SecurityException e) {
            NfcSessionService.error="Rouvre l’application pour reprendre";
        }
    }
}
