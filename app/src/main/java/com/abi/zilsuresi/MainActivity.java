package com.abi.zilsuresi;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int REQ_PERMS = 1;
    private static final String[] PERMS = {
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_CONTACTS
    };

    private final List<CallStore.Call> calls = new ArrayList<>();
    private final Map<String, String> nameCache = new HashMap<>();
    private final SimpleDateFormat fmt = new SimpleDateFormat("dd.MM.yyyy  HH:mm:ss", new Locale("tr"));

    private TextView status;
    private Button permButton;
    private TextView empty;
    private CallAdapter adapter;

    private final SharedPreferences.OnSharedPreferenceChangeListener listener =
            (sp, key) -> runOnUiThread(this::reload);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int pad = dp(16);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, 0);
        root.setFitsSystemWindows(true);

        TextView title = new TextView(this);
        title.setText("Zil Süresi");
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        status = new TextView(this);
        status.setTextSize(14);
        status.setPadding(0, dp(4), 0, dp(8));
        root.addView(status);

        permButton = new Button(this);
        permButton.setText("İzinleri ver");
        permButton.setOnClickListener(v -> requestPermissions(PERMS, REQ_PERMS));
        root.addView(permButton);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button battery = new Button(this);
        battery.setText("Pil ayarı");
        battery.setOnClickListener(v -> {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null));
            startActivity(i);
        });
        Button clear = new Button(this);
        clear.setText("Listeyi temizle");
        clear.setOnClickListener(v -> {
            CallStore.clear(this);
            reload();
        });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(battery, half);
        row.addView(clear, new LinearLayout.LayoutParams(half));
        root.addView(row);

        empty = new TextView(this);
        empty.setText("Henüz kayıt yok.\nBiri aradığında burada kaç saniye çaldığı görünecek.");
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, dp(40), 0, 0);
        root.addView(empty);

        ListView list = new ListView(this);
        adapter = new CallAdapter();
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        if (!hasCorePerms()) requestPermissions(PERMS, REQ_PERMS);
    }

    @Override
    protected void onResume() {
        super.onResume();
        CallStore.prefs(this).registerOnSharedPreferenceChangeListener(listener);
        updateStatus();
        reload();
    }

    @Override
    protected void onPause() {
        super.onPause();
        CallStore.prefs(this).unregisterOnSharedPreferenceChangeListener(listener);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        nameCache.clear();
        updateStatus();
        reload();
    }

    private boolean granted(String p) {
        return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasCorePerms() {
        return granted(Manifest.permission.READ_PHONE_STATE)
                && granted(Manifest.permission.READ_CALL_LOG);
    }

    private void updateStatus() {
        if (hasCorePerms()) {
            status.setText("Çalışıyor. Uygulamayı kapatsan da aramaları kaydeder.\n"
                    + "Samsung'da \"Pil ayarı\" > Pil > \"Kısıtlanmamış\" seçersen daha güvenilir olur.");
            permButton.setVisibility(granted(Manifest.permission.READ_CONTACTS) ? View.GONE : View.VISIBLE);
            permButton.setText("Rehber izni ver (isim göstermek için)");
        } else {
            status.setText("Çalışması için \"Telefon\" ve \"Arama kayıtları\" izinleri gerekli.");
            permButton.setVisibility(View.VISIBLE);
            permButton.setText("İzinleri ver");
        }
    }

    private void reload() {
        calls.clear();
        calls.addAll(CallStore.all(this));
        adapter.notifyDataSetChanged();
        empty.setVisibility(calls.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private String nameFor(String number) {
        if (number == null || number.isEmpty()) return "Bilinmeyen / gizli numara";
        if (!granted(Manifest.permission.READ_CONTACTS)) return number;
        if (nameCache.containsKey(number)) return nameCache.get(number);
        String name = number;
        Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        try (Cursor c = getContentResolver().query(uri,
                new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) name = c.getString(0) + "  (" + number + ")";
        } catch (Exception ignored) {
        }
        nameCache.put(number, name);
        return name;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private class CallAdapter extends BaseAdapter {
        @Override public int getCount() { return calls.size(); }
        @Override public Object getItem(int i) { return calls.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            Context ctx = MainActivity.this;
            LinearLayout box;
            TextView who, ring, when;
            if (convert == null) {
                box = new LinearLayout(ctx);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setPadding(0, dp(10), 0, dp(10));
                who = new TextView(ctx);
                who.setTextSize(17);
                who.setTypeface(Typeface.DEFAULT_BOLD);
                ring = new TextView(ctx);
                ring.setTextSize(16);
                when = new TextView(ctx);
                when.setTextSize(13);
                box.addView(who);
                box.addView(ring);
                box.addView(when);
            } else {
                box = (LinearLayout) convert;
                who = (TextView) box.getChildAt(0);
                ring = (TextView) box.getChildAt(1);
                when = (TextView) box.getChildAt(2);
            }

            CallStore.Call c = calls.get(pos);
            long sec = Math.round(c.durationMs / 1000.0);
            String result;
            int color;
            switch (c.result) {
                case CallStore.RESULT_ANSWERED:
                    result = "Açıldı";
                    color = Color.parseColor("#1E9E4A");
                    break;
                case CallStore.RESULT_WAITING:
                    result = "Başka görüşme sırasında geldi";
                    color = Color.parseColor("#C77700");
                    break;
                default:
                    result = "Açılmadı";
                    color = Color.parseColor("#D93025");
            }
            who.setText(nameFor(c.number));
            ring.setText(sec + " saniye çaldı  ·  " + result);
            ring.setTextColor(color);
            when.setText(fmt.format(new Date(c.time)));
            return box;
        }
    }
}
