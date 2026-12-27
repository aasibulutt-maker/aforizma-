package com.venice.aforizma;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.widget.Toast;

public class PlayerService extends Service {

    static final String CH = "player";
    static final int ID = 1;

    MediaPlayer mp;
    String title = "";
    boolean ready = false;
    Handler h = new Handler(Looper.getMainLooper());

    @Override
    public int onStartCommand(Intent it, int flags, int startId) {
        if (it == null) return START_NOT_STICKY;
        String act = it.getAction();

        if ("pause".equals(act)) { toggle(); return START_NOT_STICKY; }
        if ("stop".equals(act)) { stopAll(); return START_NOT_STICKY; }

        String vid = it.getStringExtra("id");
        if (vid == null) return START_NOT_STICKY;
        String t = it.getStringExtra("title");
        title = t == null ? "" : t;

        startFg("Yükleniyor…");
        new Thread(() -> load(vid)).start();
        return START_NOT_STICKY;
    }

    void load(String vid) {
        try {
            release();
            String url = Yt.audioUrl(vid);
            if (url == null) throw new Exception("ses akışı alınamadı");

            mp = new MediaPlayer();
            mp.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setDataSource(url);
            mp.prepare();
            mp.start();
            ready = true;
            startFg(title.isEmpty() ? "Çalıyor" : title);
        } catch (Exception e) {
            ui("Hata: " + e.getMessage());
            stopAll();
        }
    }

    void toggle() {
        if (mp == null || !ready) return;
        if (mp.isPlaying()) { mp.pause(); startFg(title + " · duraklatıldı"); }
        else { mp.start(); startFg(title); }
    }

    PendingIntent pi(String a) {
        Intent i = new Intent(this, PlayerService.class);
        i.setAction(a);
        return PendingIntent.getService(this, a.hashCode(), i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    void startFg(String text) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel(CH, "Çalar", NotificationManager.IMPORTANCE_LOW));

        PendingIntent content = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH)
                : new Notification.Builder(this);

        b.setContentTitle("Aforizma")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentIntent(content)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_media_pause, "Duraklat", pi("pause")).build())
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_menu_close_clear_cancel, "Durdur", pi("stop")).build());

        if (Build.VERSION.SDK_INT >= 29)
            startForeground(ID, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else
            startForeground(ID, b.build());
    }

    void release() {
        if (mp != null) {
            try { mp.stop(); } catch (Exception e) { }
            mp.release();
            mp = null;
        }
        ready = false;
    }

    void stopAll() {
        release();
        stopForeground(true);
        stopSelf();
    }

    void ui(String m) {
        h.post(() -> Toast.makeText(this, m, Toast.LENGTH_LONG).show());
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public void onDestroy() {
        release();
        super.onDestroy();
    }
}
