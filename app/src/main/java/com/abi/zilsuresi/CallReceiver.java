package com.abi.zilsuresi;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.telephony.TelephonyManager;

/**
 * Telefon durumunu dinler:
 *  RINGING  -> çalmaya başladı, saati not et
 *  OFFHOOK  -> açıldı, süreyi kaydet
 *  IDLE     -> açılmadan bitti, süreyi kaydet
 * Android aynı olayı bazen iki kez gönderir (bir numarasız, bir numaralı);
 * durum bilgisi kalıcı olarak saklandığı için çift kayıt oluşmaz.
 */
public class CallReceiver extends BroadcastReceiver {

    private static final String STATE_PREFS = "ring_state";
    private static final String K_START_ELAPSED = "startElapsed";
    private static final String K_START_WALL = "startWall";
    private static final String K_NUMBER = "number";
    private static final String K_WAITING = "waiting";
    private static final String K_LAST = "last";

    @Override
    @SuppressWarnings("deprecation")
    public void onReceive(Context context, Intent intent) {
        if (!TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) return;

        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        if (state == null) return;
        String number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);

        SharedPreferences sp = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = sp.edit();
        long startElapsed = sp.getLong(K_START_ELAPSED, 0);
        String last = sp.getString(K_LAST, TelephonyManager.EXTRA_STATE_IDLE);

        if (TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
            if (startElapsed == 0) {
                ed.putLong(K_START_ELAPSED, SystemClock.elapsedRealtime());
                ed.putLong(K_START_WALL, System.currentTimeMillis());
                ed.putBoolean(K_WAITING, TelephonyManager.EXTRA_STATE_OFFHOOK.equals(last));
                ed.putString(K_NUMBER, "");
            }
            if (number != null && !number.isEmpty()) {
                ed.putString(K_NUMBER, number);
            }
        } else if (startElapsed != 0) {
            // Çalma bitti: ya açıldı (OFFHOOK) ya da açılmadan kapandı (IDLE)
            CallStore.Call call = new CallStore.Call();
            call.time = sp.getLong(K_START_WALL, System.currentTimeMillis());
            call.durationMs = Math.max(0, SystemClock.elapsedRealtime() - startElapsed);
            call.number = sp.getString(K_NUMBER, "");
            if ((call.number == null || call.number.isEmpty()) && number != null) {
                call.number = number;
            }
            boolean waiting = sp.getBoolean(K_WAITING, false);
            if (waiting) {
                call.result = CallStore.RESULT_WAITING;
            } else if (TelephonyManager.EXTRA_STATE_OFFHOOK.equals(state)) {
                call.result = CallStore.RESULT_ANSWERED;
            } else {
                call.result = CallStore.RESULT_MISSED;
            }
            CallStore.add(context, call);

            ed.remove(K_START_ELAPSED).remove(K_START_WALL).remove(K_NUMBER).remove(K_WAITING);
        }

        ed.putString(K_LAST, state);
        ed.commit();
    }
}
