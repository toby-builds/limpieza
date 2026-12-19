package com.toby.limpieza;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

public class Scheduler {

    public static PendingIntent pending(Context ctx, String ruleId) {
        Intent i = new Intent(ctx, AlarmReceiver.class);
        i.setAction("com.toby.limpieza.RUN." + ruleId);
        i.putExtra("ruleId", ruleId);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(ctx, ruleId.hashCode(), i, flags);
    }

    /**
     * Siguiente hueco de la rejilla que empieza cuando el guardo la regla.
     * Asi el horario no se corre: si guardo cada 6 horas a las 9:00, limpia a
     * las 15:00, 21:00, 3:00... y no "a las 9:07 porque la corrida anterior
     * tardo siete minutos".
     */
    public static long nextSlot(Rule r, long now) {
        long step = r.intervalMs();
        if (step < 60000L) step = 60000L;
        long anchor = r.createdAt > 0L ? r.createdAt : now;
        if (anchor > now) anchor = now;
        long k = (now - anchor) / step + 1L;
        return anchor + k * step;
    }

    public static void schedule(Context ctx, Rule r) {
        long now = System.currentTimeMillis();
        if (r.nextRunAt <= now) r.nextRunAt = nextSlot(r, now);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pending(ctx, r.id);
        try {
            if (am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.nextRunAt, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.nextRunAt, pi);
            }
        } catch (SecurityException e) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.nextRunAt, pi);
            } catch (Throwable ignored) {}
        } catch (Throwable t) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.nextRunAt, pi);
            } catch (Throwable ignored) {}
        }
    }

    public static void cancel(Context ctx, String ruleId) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.cancel(pending(ctx, ruleId));
    }
}
