package com.toby.limpieza;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;

/** Corre una limpieza programada sin que el sistema la corte a los pocos segundos. */
public class CleanupService extends Service {
    static final String CHANNEL_RUN = "limpieza_en_curso";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        final String ruleId = intent == null ? null : intent.getStringExtra("ruleId");
        startInForeground();
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    RuleStore store = new RuleStore(CleanupService.this);
                    Rule r = store.find(ruleId);
                    if (r != null) {
                        Cleaner.Result res = Cleaner.run(CleanupService.this, r);
                        r.lastRunAt = System.currentTimeMillis();
                        r.lastResult = res.lineFor(r.foldersShort(), r.ageLabel());
                        store.save(r);
                        Notifier.done(CleanupService.this, res.lineFor(r.foldersShort(), r.ageLabel()));
                    }
                } catch (Throwable t) {
                    Notifier.error(CleanupService.this, t);
                } finally {
                    try { stopForeground(true); } catch (Throwable ignored) {}
                    stopSelf();
                }
            }
        });
        worker.start();
        return START_NOT_STICKY;
    }

    private void startInForeground() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CHANNEL_RUN) == null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL_RUN, "Limpiando",
                        NotificationManager.IMPORTANCE_MIN);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
            Notification n = new Notification.Builder(this, CHANNEL_RUN)
                    .setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle("Limpieza")
                    .setContentText("Limpiando…")
                    .setOngoing(true)
                    .build();
            startForeground(3, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } catch (Throwable ignored) {}
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
