package fr.monbadge.android;
import android.content.*;
public final class PlanReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){Plan.reconcile(context);}
}
