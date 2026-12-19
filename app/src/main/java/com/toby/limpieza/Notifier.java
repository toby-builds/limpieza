package com.toby.limpieza;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

public class Notifier {
    private static final String CHANNEL = "limpieza";

    private static void channel(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Limpieza", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
    }

    public static void done(Context ctx, String message) {
        try {
            channel(ctx);
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            Notification n = new Notification.Builder(ctx, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle("Limpieza")
                    .setContentText(message)
                    .setAutoCancel(true)
                    .build();
            nm.notify(1, n);
        } catch (Throwable ignored) {}
    }

    public static void error(Context ctx, Throwable t) {
        try {
            channel(ctx);
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            Notification n = new Notification.Builder(ctx, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle("Limpieza")
                    .setContentText("No se pudo completar la limpieza.")
                    .setAutoCancel(true)
                    .build();
            nm.notify(2, n);
        } catch (Throwable ignored) {}
    }
}
