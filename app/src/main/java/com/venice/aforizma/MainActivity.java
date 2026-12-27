package com.venice.aforizma;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    EditText q;
    ListView list;
    TextView bar;
    ArrayAdapter<String> ad;
    List<Yt.Item> data = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                   != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int d = (int) (12 * getResources().getDisplayMetrics().density);
        root.setPadding(d, d, d, d);

        LinearLayout top = new LinearLayout(this);
        q = new EditText(this);
        q.setHint("Şarkı ara");
        q.setSingleLine(true);
        top.addView(q, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button go = new Button(this);
        go.setText("Ara");
        go.setOnClickListener(v -> search());
        top.addView(go);
        root.addView(top);

        list = new ListView(this);
        ad = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        list.setAdapter(ad);
        root.addView(list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        bar = new TextView(this);
        bar.setText("Hazır");
        root.addView(bar);

        Button stop = new Button(this);
        stop.setText("Durdur");
        stop.setOnClickListener(v -> send("stop", null, null));
        root.addView(stop);

        list.setOnItemClickListener((p, v, pos, id) -> {
            Yt.Item i = data.get(pos);
            send(null, i.id, i.title);
            bar.setText("Çalıyor: " + i.title);
        });

        list.setOnItemLongClickListener((p, v, pos, id) -> {
            download(data.get(pos));
            return true;
        });

        setContentView(root);
    }

    void search() {
        String s = q.getText().toString().trim();
        if (s.isEmpty()) return;
        bar.setText("Aranıyor…");
        new Thread(() -> {
            List<Yt.Item> r = Yt.search(s);
            runOnUiThread(() -> {
                data.clear();
                data.addAll(r);
                ad.clear();
                for (Yt.Item i : r) ad.add(i.title + "\n" + i.author + "  " + i.dur);
                ad.notifyDataSetChanged();
                bar.setText(r.isEmpty() ? "Sonuç yok" : r.size() + " sonuç · uzun bas = indir");
            });
        }).start();
    }

    void send(String act, String id, String title) {
        Intent i = new Intent(this, PlayerService.class);
        if (act != null) i.setAction(act);
        if (id != null) { i.putExtra("id", id); i.putExtra("title", title); }
        startForegroundService(i);
    }

    void download(Yt.Item it) {
        bar.setText("İndiriliyor…");
        new Thread(() -> {
            try {
                String u = Yt.audioUrl(it.id);
                if (u == null) throw new Exception("akış yok");
                HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
                c.setRequestProperty("User-Agent", Yt.CLIENTS[0][3]);
                c.setRequestProperty("Range", "bytes=0-");

                File dir = new File(getExternalFilesDir(null), "muzik");
                dir.mkdirs();
                String safe = it.title.replaceAll("[^a-zA-Z0-9ğüşıöçĞÜŞİÖÇ ]", "_");
                if (safe.length() > 60) safe = safe.substring(0, 60);
                File out = new File(dir, safe + ".m4a");

                InputStream in = c.getInputStream();
                FileOutputStream o = new FileOutputStream(out);
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
                in.close();
                o.close();
                runOnUiThread(() -> bar.setText("İndirildi: " + out.getName()));
            } catch (Exception e) {
                runOnUiThread(() -> bar.setText("İndirme hatası: " + e.getMessage()));
            }
        }).start();
    }
}
