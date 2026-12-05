package com.abi.zilsuresi;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Kayıtları telefonun içinde saklar. Hiçbir yere gönderilmez. */
public class CallStore {

    public static final int RESULT_MISSED = 0;    // açılmadı (reddedildi veya arayan kapattı)
    public static final int RESULT_ANSWERED = 1;  // açıldı
    public static final int RESULT_WAITING = 2;   // başka bir görüşme sırasında geldi

    static final String PREFS = "calls";
    static final String KEY_LIST = "list";
    private static final int MAX = 500;

    public static class Call {
        public long time;      // çalmaya başladığı an (saat)
        public long durationMs; // kaç milisaniye çaldı
        public String number;
        public int result;
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized void add(Context c, Call call) {
        JSONArray old = read(c);
        JSONArray fresh = new JSONArray();
        try {
            JSONObject o = new JSONObject();
            o.put("t", call.time);
            o.put("d", call.durationMs);
            o.put("n", call.number == null ? "" : call.number);
            o.put("r", call.result);
            fresh.put(o);
            for (int i = 0; i < old.length() && fresh.length() < MAX; i++) {
                fresh.put(old.get(i));
            }
        } catch (JSONException ignored) {
        }
        prefs(c).edit().putString(KEY_LIST, fresh.toString()).apply();
    }

    public static synchronized List<Call> all(Context c) {
        JSONArray arr = read(c);
        List<Call> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Call call = new Call();
            call.time = o.optLong("t");
            call.durationMs = o.optLong("d");
            call.number = o.optString("n", "");
            call.result = o.optInt("r");
            out.add(call);
        }
        return out;
    }

    public static synchronized void clear(Context c) {
        prefs(c).edit().remove(KEY_LIST).apply();
    }

    private static JSONArray read(Context c) {
        try {
            return new JSONArray(prefs(c).getString(KEY_LIST, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }
}
